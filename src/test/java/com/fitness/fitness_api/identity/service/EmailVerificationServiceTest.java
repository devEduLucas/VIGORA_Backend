package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.domain.Usuario;
import com.fitness.fitness_api.identity.domain.UsuarioStatus;
import com.fitness.fitness_api.identity.repository.EmailVerificationRepository;
import com.fitness.fitness_api.identity.repository.EmailVerificationRepository.EmailVerificationToken;
import com.fitness.fitness_api.identity.repository.UsuarioRepository;
import com.fitness.fitness_api.identity.security.EmailVerificationProperties;
import com.fitness.fitness_api.shared.api.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
class EmailVerificationServiceTest {

    @Mock private EmailVerificationRepository verificationRepository;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private EmailVerificationEmailSender emailSender;

    private EmailVerificationService service;
    private final EmailVerificationProperties properties = new EmailVerificationProperties(
        Duration.ofMinutes(30), "no-reply@vigora.example",
        "https://vigora-backend.onrender.com/api/v1/auth/email/verification/link"
    );

    @BeforeEach
    void setUp() {
        service = new EmailVerificationService(
            verificationRepository, usuarioRepository, emailSender, properties
        );
    }

    @Test
    void requestNormalizesEmailAndPersistsOnlyTheHashAfterDelivery() throws Exception {
        UUID userId = UUID.randomUUID();
        Usuario user = new Usuario();
        user.setId(userId);
        user.setEmail("person@example.com");
        user.setStatus(UsuarioStatus.ATIVO);
        when(emailSender.isAvailable()).thenReturn(true);
        when(usuarioRepository.findByEmailIgnoreCase("person@example.com")).thenReturn(Optional.of(user));

        service.requestVerification(" PERSON@EXAMPLE.COM ");

        ArgumentCaptor<String> rawToken = ArgumentCaptor.forClass(String.class);
        verify(emailSender).sendVerificationLink(eq("person@example.com"), isNull(), rawToken.capture());
        ArgumentCaptor<String> storedHash = ArgumentCaptor.forClass(String.class);
        ArgumentCaptor<LocalDateTime> expiry = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(verificationRepository).issueForUser(eq(userId), storedHash.capture(), expiry.capture());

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

        assertDoesNotThrow(() -> service.requestVerification("unknown@example.com"));

        verify(emailSender, never()).sendVerificationLink(anyString(), any(), anyString());
        verify(verificationRepository, never()).issueForUser(any(), anyString(), any());
    }

    @Test
    void rejectsRequestWhenEmailDeliveryIsNotConfigured() {
        when(emailSender.isAvailable()).thenReturn(false);

        ApiException exception = assertThrows(ApiException.class,
            () -> service.requestVerification("person@example.com"));

        assertEquals("EMAIL_VERIFICATION_UNAVAILABLE", exception.getCode());
        verify(usuarioRepository, never()).findByEmailIgnoreCase(anyString());
    }

    @Test
    void doesNotPersistTokenWhenProviderRejectsTheMessage() {
        UUID userId = UUID.randomUUID();
        Usuario user = new Usuario();
        user.setId(userId);
        user.setEmail("person@example.com");
        user.setStatus(UsuarioStatus.ATIVO);
        when(emailSender.isAvailable()).thenReturn(true);
        when(usuarioRepository.findByEmailIgnoreCase("person@example.com")).thenReturn(Optional.of(user));
        doThrow(new EmailDeliveryException("provider unavailable"))
            .when(emailSender).sendVerificationLink(eq("person@example.com"), isNull(), anyString());

        ApiException exception = assertThrows(ApiException.class,
            () -> service.requestVerification("person@example.com"));

        assertEquals("EMAIL_VERIFICATION_UNAVAILABLE", exception.getCode());
        verify(verificationRepository, never()).issueForUser(any(), anyString(), any());
    }

    @Test
    void confirmsValidTokenAndMarksEmailVerified() {
        String rawToken = "A".repeat(43);
        UUID userId = UUID.randomUUID();
        UUID tokenId = UUID.randomUUID();
        when(verificationRepository.findByHashForUpdate(sha256(rawToken))).thenReturn(Optional.of(
            new EmailVerificationToken(
                tokenId, userId, LocalDateTime.now(ZoneOffset.UTC).plusMinutes(10),
                null, UsuarioStatus.ATIVO.name(), null
            )
        ));
        when(verificationRepository.markEmailVerified(tokenId, userId)).thenReturn(true);

        service.confirmEmail(rawToken);

        verify(verificationRepository).markEmailVerified(tokenId, userId);
    }

    @Test
    void rejectsExpiredOrUsedTokensWithoutMarkingTheAddressVerified() {
        String rawToken = "B".repeat(43);
        when(verificationRepository.findByHashForUpdate(sha256(rawToken))).thenReturn(Optional.of(
            new EmailVerificationToken(
                UUID.randomUUID(), UUID.randomUUID(), LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1),
                null, UsuarioStatus.ATIVO.name(), null
            )
        ));

        ApiException exception = assertThrows(ApiException.class, () -> service.confirmEmail(rawToken));

        assertEquals("INVALID_EMAIL_VERIFICATION_TOKEN", exception.getCode());
        verify(verificationRepository, never()).markEmailVerified(any(), any());
    }

    @Test
    void rejectsTokensForAlreadyVerifiedAccounts() {
        String rawToken = "C".repeat(43);
        when(verificationRepository.findByHashForUpdate(sha256(rawToken))).thenReturn(Optional.of(
            new EmailVerificationToken(
                UUID.randomUUID(), UUID.randomUUID(), LocalDateTime.now(ZoneOffset.UTC).plusMinutes(10),
                null, UsuarioStatus.ATIVO.name(), LocalDateTime.now(ZoneOffset.UTC).minusDays(1)
            )
        ));

        ApiException exception = assertThrows(ApiException.class, () -> service.confirmEmail(rawToken));

        assertEquals("INVALID_EMAIL_VERIFICATION_TOKEN", exception.getCode());
        verify(verificationRepository, never()).markEmailVerified(any(), any());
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
