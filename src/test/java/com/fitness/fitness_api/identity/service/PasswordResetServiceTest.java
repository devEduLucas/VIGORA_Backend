package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.domain.Usuario;
import com.fitness.fitness_api.identity.domain.UsuarioStatus;
import com.fitness.fitness_api.identity.dto.PasswordResetDtos.ResetPasswordRequest;
import com.fitness.fitness_api.identity.repository.PasswordResetRepository;
import com.fitness.fitness_api.identity.repository.PasswordResetRepository.PasswordResetToken;
import com.fitness.fitness_api.identity.repository.UsuarioRepository;
import com.fitness.fitness_api.identity.security.PasswordResetProperties;
import com.fitness.fitness_api.shared.api.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mail.MailSendException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock private PasswordResetRepository resetRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private PasswordResetEmailSender emailSender;

    private PasswordResetService service;
    private final PasswordResetProperties properties = new PasswordResetProperties(
        Duration.ofMinutes(30), "no-reply@vigora.example",
        "https://app.vigora.example/reset-password", "smtp.vigora.example"
    );

    @BeforeEach
    void setUp() {
        service = new PasswordResetService(
            resetRepository, usuarioRepository, passwordEncoder, emailSender, properties
        );
    }

    @Test
    void acceptsVigoraMobileDeepLinkAsPasswordResetTarget() {
        PasswordResetProperties mobileProperties = new PasswordResetProperties(
            Duration.ofMinutes(30), "no-reply@vigora.example",
            "vigora://reset-password", "smtp.vigora.example"
        );

        assertTrue(mobileProperties.hasDeliveryConfiguration());
    }

    @Test
    void requestNormalizesEmailAndPersistsOnlyTheHashAfterEmailWasAccepted() throws Exception {
        UUID userId = UUID.randomUUID();
        Usuario user = new Usuario();
        user.setId(userId);
        user.setEmail("person@example.com");
        user.setStatus(UsuarioStatus.ATIVO);
        when(emailSender.isAvailable()).thenReturn(true);
        when(usuarioRepository.findByEmailIgnoreCase("person@example.com")).thenReturn(Optional.of(user));

        service.requestPasswordReset(" PERSON@EXAMPLE.COM ");

        ArgumentCaptor<String> rawToken = ArgumentCaptor.forClass(String.class);
        verify(emailSender).sendResetLink(eq("person@example.com"), rawToken.capture());
        ArgumentCaptor<String> storedHash = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<LocalDateTime> expiry = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(resetRepository).issueForUser(eq(userId), storedHash.capture(), expiry.capture());

        String token = rawToken.getValue();
        assertEquals(43, token.length());
        assertEquals(64, storedHash.getValue().length());
        assertNotEquals(token, storedHash.getValue());
        assertEquals(sha256(token), storedHash.getValue());
        assertTrue(expiry.getValue().isAfter(LocalDateTime.now(ZoneOffset.UTC)));
        assertTrue(expiry.getValue().isBefore(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(31)));
    }

    @Test
    void doesNotRevealWhetherAnAccountExists() {
        when(emailSender.isAvailable()).thenReturn(true);
        when(usuarioRepository.findByEmailIgnoreCase("unknown@example.com")).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> service.requestPasswordReset("unknown@example.com"));

        verify(emailSender, never()).sendResetLink(anyString(), anyString());
        verify(resetRepository, never()).issueForUser(any(), anyString(), any());
    }

    @Test
    void reportsDeliveryFailureAndDoesNotPersistAResetTokenWhenMailDeliveryFails() {
        UUID userId = UUID.randomUUID();
        Usuario user = new Usuario();
        user.setId(userId);
        user.setEmail("person@example.com");
        user.setStatus(UsuarioStatus.ATIVO);
        when(emailSender.isAvailable()).thenReturn(true);
        when(usuarioRepository.findByEmailIgnoreCase("person@example.com")).thenReturn(Optional.of(user));
        doThrow(new MailSendException("provider unavailable"))
            .when(emailSender).sendResetLink(eq("person@example.com"), anyString());

        ApiException exception = assertThrows(ApiException.class,
            () -> service.requestPasswordReset("person@example.com"));

        assertEquals("PASSWORD_RESET_UNAVAILABLE", exception.getCode());
        verify(resetRepository, never()).issueForUser(any(), anyString(), any());
    }

    @Test
    void resetsPasswordAndReliesOnRepositoryToRevokeAllRefreshSessions() {
        String rawToken = "A".repeat(43);
        UUID userId = UUID.randomUUID();
        when(resetRepository.findByHashForUpdate(sha256(rawToken))).thenReturn(Optional.of(
            new PasswordResetToken(
                UUID.randomUUID(), userId, LocalDateTime.now(ZoneOffset.UTC).plusMinutes(10),
                null, UsuarioStatus.ATIVO.name()
            )
        ));
        when(passwordEncoder.encode("NovaSenhaSegura123!")).thenReturn("$2a$12$new-hash");
        when(resetRepository.updatePasswordAndRevokeSessions(userId, "$2a$12$new-hash")).thenReturn(true);

        service.resetPassword(new ResetPasswordRequest(rawToken, "NovaSenhaSegura123!"));

        verify(resetRepository).updatePasswordAndRevokeSessions(userId, "$2a$12$new-hash");
    }

    @Test
    void rejectsExpiredOrPreviouslyUsedTokensWithoutChangingThePassword() {
        String rawToken = "B".repeat(43);
        when(resetRepository.findByHashForUpdate(sha256(rawToken))).thenReturn(Optional.of(
            new PasswordResetToken(
                UUID.randomUUID(), UUID.randomUUID(), LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1),
                null, UsuarioStatus.ATIVO.name()
            )
        ));

        ApiException exception = assertThrows(ApiException.class, () ->
            service.resetPassword(new ResetPasswordRequest(rawToken, "NovaSenhaSegura123!"))
        );

        assertEquals("INVALID_PASSWORD_RESET_TOKEN", exception.getCode());
        verify(passwordEncoder, never()).encode(anyString());
        verify(resetRepository, never()).updatePasswordAndRevokeSessions(any(), anyString());
    }

    @Test
    void rejectsPasswordsLongerThanBcryptByteLimit() {
        String rawToken = "C".repeat(43);
        String tooLongInUtf8 = "á".repeat(37);

        ApiException exception = assertThrows(ApiException.class, () ->
            service.resetPassword(new ResetPasswordRequest(rawToken, tooLongInUtf8))
        );

        assertEquals(74, tooLongInUtf8.getBytes(StandardCharsets.UTF_8).length);
        assertEquals("INVALID_PASSWORD", exception.getCode());
        verify(resetRepository, never()).findByHashForUpdate(anyString());
        verify(passwordEncoder, never()).encode(anyString());
    }

    private static String sha256(String token) {
        try {
            return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8))
            );
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
