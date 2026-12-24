package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.exception.RateLimitExceededException;
import com.fitness.fitness_api.identity.security.ClientAddressResolver;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class AuthRateLimitServiceIntegrationTest {
    @Autowired private AuthRateLimitService rateLimitService;
    @Autowired private ClientAddressResolver clientAddressResolver;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void limitsRepeatedLoginAttemptsForTheSameAccountAndAddressWithoutLockingTheAccountGlobally() {
        String email = "rate-limit-" + UUID.randomUUID() + "@vigora.invalid";
        String ip = "198.51.100.17";
        for (int attempt = 0; attempt < 5; attempt++) {
            assertDoesNotThrow(() -> rateLimitService.checkLoginAllowed(email, ip));
        }
        RateLimitExceededException exception = assertThrows(RateLimitExceededException.class,
            () -> rateLimitService.checkLoginAllowed(email, ip));
        assertTrue(exception.getRetryAfterSeconds() > 0);
        assertDoesNotThrow(() -> rateLimitService.checkLoginAllowed(
            "another-" + UUID.randomUUID() + "@vigora.invalid", ip));
        assertDoesNotThrow(() -> rateLimitService.checkLoginAllowed(email, "198.51.100.18"));
    }

    @Test
    void storesOnlyHmacFingerprintsInsteadOfRawEmailOrIp() {
        String email = "private-" + UUID.randomUUID() + "@vigora.invalid";
        rateLimitService.checkLoginAllowed(email, "203.0.113.29");
        Integer rowsWithRawEmail = jdbc.queryForObject(
            "SELECT COUNT(*) FROM auth_rate_limit_buckets WHERE subject_hash = ?",
            Integer.class, email);
        Integer fingerprintLength = jdbc.queryForObject(
            "SELECT MAX(CHAR_LENGTH(subject_hash)) FROM auth_rate_limit_buckets WHERE scope = 'LOGIN_ACCOUNT_IP'",
            Integer.class);
        assertEquals(0, rowsWithRawEmail);
        assertEquals(64, fingerprintLength);
    }

    @Test
    void doesNotTrustForwardedForByDefault() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.10");
        request.addHeader("X-Forwarded-For", "198.51.100.200");
        assertEquals("10.0.0.10", clientAddressResolver.resolve(request));
    }

    @Test
    void appliesRegistrationAndRefreshLimits() {
        String registrationIp = "192.0.2.75";
        for (int attempt = 0; attempt < 5; attempt++) {
            assertDoesNotThrow(() -> rateLimitService.checkRegistrationAllowed(registrationIp));
        }
        assertThrows(RateLimitExceededException.class,
            () -> rateLimitService.checkRegistrationAllowed(registrationIp));

        String refreshIp = "192.0.2.76";
        for (int attempt = 0; attempt < 30; attempt++) {
            assertDoesNotThrow(() -> rateLimitService.checkRefreshAllowed(refreshIp));
        }
        assertThrows(RateLimitExceededException.class,
            () -> rateLimitService.checkRefreshAllowed(refreshIp));
    }

    @Test
    void rateLimitsPasswordResetRequestsAndCompletionsSeparatelyByClientAddress() {
        String requestIp = "password-reset-request-" + UUID.randomUUID();
        for (int attempt = 0; attempt < 5; attempt++) {
            assertDoesNotThrow(() -> rateLimitService.checkPasswordResetRequestAllowed(requestIp));
        }
        assertThrows(RateLimitExceededException.class,
            () -> rateLimitService.checkPasswordResetRequestAllowed(requestIp));

        String completionIp = "password-reset-completion-" + UUID.randomUUID();
        for (int attempt = 0; attempt < 10; attempt++) {
            assertDoesNotThrow(() -> rateLimitService.checkPasswordResetCompletionAllowed(completionIp));
        }
        assertThrows(RateLimitExceededException.class,
            () -> rateLimitService.checkPasswordResetCompletionAllowed(completionIp));
    }

    @Test
    void limitsEmailVerificationRequestsByIpAndAccountIpAndLimitsTokenConfirmationAttempts() {
        String accountEmail = "verify-limit-" + UUID.randomUUID() + "@vigora.invalid";
        String accountIp = "email-verify-account-" + UUID.randomUUID();
        for (int attempt = 0; attempt < 3; attempt++) {
            assertDoesNotThrow(() -> rateLimitService.checkEmailVerificationRequestAllowed(accountEmail, accountIp));
        }
        assertThrows(RateLimitExceededException.class,
            () -> rateLimitService.checkEmailVerificationRequestAllowed(accountEmail, accountIp));

        String sharedIp = "email-verify-shared-" + UUID.randomUUID();
        for (int attempt = 0; attempt < 5; attempt++) {
            String distinctEmail = "distinct-" + attempt + "-" + UUID.randomUUID() + "@vigora.invalid";
            assertDoesNotThrow(() -> rateLimitService.checkEmailVerificationRequestAllowed(distinctEmail, sharedIp));
        }
        assertThrows(RateLimitExceededException.class,
            () -> rateLimitService.checkEmailVerificationRequestAllowed(
                "another-" + UUID.randomUUID() + "@vigora.invalid", sharedIp));

        String confirmationIp = "email-verify-confirm-" + UUID.randomUUID();
        for (int attempt = 0; attempt < 10; attempt++) {
            assertDoesNotThrow(() -> rateLimitService.checkEmailVerificationCompletionAllowed(confirmationIp));
        }
        assertThrows(RateLimitExceededException.class,
            () -> rateLimitService.checkEmailVerificationCompletionAllowed(confirmationIp));
    }
}
