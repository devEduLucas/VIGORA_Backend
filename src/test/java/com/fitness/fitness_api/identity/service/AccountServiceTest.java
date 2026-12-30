package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.dto.ProfileDtos.DeleteAccountRequest;
import com.fitness.fitness_api.identity.repository.AccountRepository;
import com.fitness.fitness_api.shared.api.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock private AccountRepository repository;
    @Mock private PasswordEncoder encoder;
    @Mock private GoogleIdTokenVerifier googleTokenVerifier;

    @Test
    void deletesAccountAfterCorrectPasswordConfirmation() {
        UUID userId = UUID.randomUUID();
        when(repository.passwordHash(userId)).thenReturn("encoded-password");
        when(encoder.matches("correct-password", "encoded-password")).thenReturn(true);

        AccountService service = new AccountService(repository, encoder, googleTokenVerifier);
        service.delete(userId, new DeleteAccountRequest("correct-password", null));

        verify(repository).delete(userId);
        verifyNoInteractions(googleTokenVerifier);
    }

    @Test
    void deletesAccountAfterVerifiedGoogleIdentityMatchesAccountEmail() {
        UUID userId = UUID.randomUUID();
        when(repository.passwordHash(userId)).thenReturn("unusable-google-password");
        when(googleTokenVerifier.verify("verified-id-token"))
            .thenReturn(new GoogleIdTokenVerifier.VerifiedGoogleIdentity("google-subject", "member@vigora.invalid", "Member"));
        when(repository.email(userId)).thenReturn("member@vigora.invalid");

        AccountService service = new AccountService(repository, encoder, googleTokenVerifier);
        service.delete(userId, new DeleteAccountRequest(null, "verified-id-token"));

        verify(repository).delete(userId);
        verifyNoInteractions(encoder);
    }

    @Test
    void refusesGoogleConfirmationForDifferentAccountEmail() {
        UUID userId = UUID.randomUUID();
        when(repository.passwordHash(userId)).thenReturn("unusable-google-password");
        when(googleTokenVerifier.verify("verified-id-token"))
            .thenReturn(new GoogleIdTokenVerifier.VerifiedGoogleIdentity("another-subject", "other@vigora.invalid", "Other"));
        when(repository.email(userId)).thenReturn("member@vigora.invalid");

        AccountService service = new AccountService(repository, encoder, googleTokenVerifier);
        assertThrows(ApiException.class,
            () -> service.delete(userId, new DeleteAccountRequest(null, "verified-id-token")));

        verify(repository, never()).delete(userId);
    }

    @Test
    void requiresExactlyOneIdentityConfirmationMethod() {
        UUID userId = UUID.randomUUID();
        when(repository.passwordHash(userId)).thenReturn("encoded-password");
        AccountService service = new AccountService(repository, encoder, googleTokenVerifier);

        assertThrows(ApiException.class,
            () -> service.delete(userId, new DeleteAccountRequest(null, null)));
        assertThrows(ApiException.class,
            () -> service.delete(userId, new DeleteAccountRequest("password", "token")));

        verify(repository, never()).delete(userId);
        verifyNoInteractions(encoder, googleTokenVerifier);
    }
}
