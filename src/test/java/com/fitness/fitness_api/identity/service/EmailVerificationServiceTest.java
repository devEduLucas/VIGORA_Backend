package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.domain.Usuario;
import com.fitness.fitness_api.identity.repository.EmailVerificationRepository;
import com.fitness.fitness_api.identity.security.EmailVerificationProperties;
import com.fitness.fitness_api.shared.api.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailVerificationServiceTest {

    @Mock private EmailVerificationRepository repository;
    @Mock private EmailVerificationEmailSender emailSender;

    private EmailVerificationService service;
    private final EmailVerificationProperties properties = new EmailVerificationProperties(
        Duration.ofHours(24),
        "no-reply@vigora.test",
        "https://web.vigora.test/verify-email",
        "smtp.vigora.test"
    );

    @BeforeEach
    void setUp() {
        service = new EmailVerificationService(repository, emailSender, properties);
    }

    @Test
    void sendsAHighEntropyTokenButPersistsOnlyItsSha256Fingerprint() {
        UUID userId = UUID.randomUUID();
        Usuario user = new Usuario();
        user.setId(userId);
        user.setEmail("pending@vigora.test");
        when(emailSender.isAvailable()).thenReturn(true);
        when(repository.issueForUser(eq(userId), anyString(), any(LocalDateTime.class))).thenReturn(true);

        service.sendForNewRegistration(user);

        ArgumentCaptor<String> rawToken = ArgumentCaptor.forClass(String.class);
        verify(emailSender).sendVerificationLink(eq("pending@vigora.test"), rawToken.capture());
        assertTrue(Pattern.matches("[A-Za-z0-9_-]{43}", rawToken.getValue()));

        ArgumentCaptor<String> storedHash = ArgumentCaptor.forClass(String.class);
        verify(repository).issueForUser(eq(userId), storedHash.capture(), any(LocalDateTime.class));
        assertTrue(Pattern.matches("[a-f0-9]{64}", storedHash.getValue()));
        assertNotEquals(rawToken.getValue(), storedHash.getValue());
    }

    @Test
    void failsClosedWhenSmtpIsNotConfiguredBeforePersistingAnAccountToken() {
        Usuario user = new Usuario();
        user.setId(UUID.randomUUID());
        user.setEmail("pending@vigora.test");
        when(emailSender.isAvailable()).thenReturn(false);

        ApiException exception = assertThrows(ApiException.class, () -> service.sendForNewRegistration(user));

        assertEquals("EMAIL_VERIFICATION_UNAVAILABLE", exception.getCode());
        assertEquals(503, exception.getStatus().value());
        verifyNoInteractions(repository);
        verify(emailSender, never()).sendVerificationLink(anyString(), anyString());
    }

    @Test
    void resendForUnknownOrAlreadyVerifiedAddressDoesNotSendAndDoesNotRevealAccountState() {
        when(emailSender.isAvailable()).thenReturn(true);
        when(repository.findPendingRecipient("unknown@vigora.test")).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> service.requestVerification(" UNKNOWN@VIGORA.TEST "));

        verify(repository).findPendingRecipient("unknown@vigora.test");
        verify(emailSender, never()).sendVerificationLink(anyString(), anyString());
        verify(repository, never()).issueForUser(any(), anyString(), any());
    }

    @Test
    void rejectsConsumedOrExpiredVerificationTokensWithTheSamePublicError() {
        when(repository.consumeAndActivate(anyString(), any(LocalDateTime.class))).thenReturn(false);

        ApiException exception = assertThrows(ApiException.class,
            () -> service.verifyEmail(new com.fitness.fitness_api.identity.dto.EmailVerificationDtos.VerifyEmailRequest(
                "A".repeat(43))));

        assertEquals("INVALID_EMAIL_VERIFICATION_TOKEN", exception.getCode());
        assertEquals(400, exception.getStatus().value());
        ArgumentCaptor<String> hash = ArgumentCaptor.forClass(String.class);
        verify(repository).consumeAndActivate(hash.capture(), any(LocalDateTime.class));
        assertTrue(Pattern.matches("[a-f0-9]{64}", hash.getValue()));
    }
}
