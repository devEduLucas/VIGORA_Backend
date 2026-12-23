package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.exception.RateLimitExceededException;
import com.fitness.fitness_api.identity.repository.AuthRateLimitRepository;
import com.fitness.fitness_api.identity.security.AuthRateLimitProperties;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Locale;

@Service
public class AuthRateLimitService {
    private static final Duration PASSWORD_RESET_WINDOW = Duration.ofMinutes(15);
    private static final int PASSWORD_RESET_REQUEST_LIMIT = 5;
    private static final int PASSWORD_RESET_COMPLETION_LIMIT = 10;
    private static final Duration EMAIL_VERIFICATION_WINDOW = Duration.ofMinutes(15);
    private static final int EMAIL_VERIFICATION_REQUEST_IP_LIMIT = 5;
    private static final int EMAIL_VERIFICATION_REQUEST_ACCOUNT_IP_LIMIT = 3;
    private static final int EMAIL_VERIFICATION_COMPLETION_IP_LIMIT = 10;

    private final AuthRateLimitRepository repository;
    private final AuthRateLimitProperties properties;
    private final SecretKey hashingKey;

    public AuthRateLimitService(
            AuthRateLimitRepository repository,
            AuthRateLimitProperties properties,
            SecretKey jwtSecretKey) {
        this.repository = repository;
        this.properties = properties;
        this.hashingKey = jwtSecretKey;
    }

    public void checkLoginAllowed(String email, String clientAddress) {
        String address = normalizeAddress(clientAddress);
        consume("LOGIN_IP", address, properties.loginWindow(), properties.loginPerIp());
        consume("LOGIN_ACCOUNT_IP", normalizeEmail(email) + "|" + address,
            properties.loginWindow(), properties.loginPerAccountIp());
    }

    public void checkRegistrationAllowed(String clientAddress) {
        consume("REGISTER_IP", normalizeAddress(clientAddress),
            properties.registrationWindow(), properties.registrationPerIp());
    }

    public void checkRefreshAllowed(String clientAddress) {
        consume("REFRESH_IP", normalizeAddress(clientAddress),
            properties.refreshWindow(), properties.refreshPerIp());
    }

    public void checkPasswordResetRequestAllowed(String clientAddress) {
        consume("PASSWORD_RESET_REQUEST_IP", normalizeAddress(clientAddress),
            PASSWORD_RESET_WINDOW, PASSWORD_RESET_REQUEST_LIMIT);
    }

    public void checkPasswordResetCompletionAllowed(String clientAddress) {
        consume("PASSWORD_RESET_COMPLETE_IP", normalizeAddress(clientAddress),
            PASSWORD_RESET_WINDOW, PASSWORD_RESET_COMPLETION_LIMIT);
    }

    public void checkEmailVerificationRequestAllowed(String email, String clientAddress) {
        String address = normalizeAddress(clientAddress);
        consume("EMAIL_VERIFY_REQUEST_IP", address,
            EMAIL_VERIFICATION_WINDOW, EMAIL_VERIFICATION_REQUEST_IP_LIMIT);
        consume("EMAIL_VERIFY_REQUEST_ACCOUNT_IP", normalizeEmail(email) + "|" + address,
            EMAIL_VERIFICATION_WINDOW, EMAIL_VERIFICATION_REQUEST_ACCOUNT_IP_LIMIT);
    }

    public void checkEmailVerificationCompletionAllowed(String clientAddress) {
        consume("EMAIL_VERIFY_COMPLETE_IP", normalizeAddress(clientAddress),
            EMAIL_VERIFICATION_WINDOW, EMAIL_VERIFICATION_COMPLETION_IP_LIMIT);
    }

    public int cleanupExpiredBuckets() {
        return repository.deleteOlderThan(Instant.now().minus(properties.cleanupRetention()));
    }

    private void consume(String scope, String subject, Duration window, int maximumAttempts) {
        long windowSeconds = Math.max(1, window.toSeconds());
        long nowSeconds = Instant.now().getEpochSecond();
        long bucketStartSeconds = Math.floorDiv(nowSeconds, windowSeconds) * windowSeconds;
        Instant bucketStart = Instant.ofEpochSecond(bucketStartSeconds);

        int attempts = repository.increment(scope, hash(scope + "\n" + subject), bucketStart, maximumAttempts);
        if (attempts > maximumAttempts) {
            long retryAfter = bucketStartSeconds + windowSeconds - nowSeconds;
            throw new RateLimitExceededException(retryAfter);
        }
    }

    private String hash(String value) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(hashingKey);
            return HexFormat.of().formatHex(mac.doFinal(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException("HMAC-SHA256 is required for auth rate-limit keys.", exception);
        }
    }

    private static String normalizeEmail(String email) {
        return email == null ? "unknown" : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizeAddress(String address) {
        return address == null || address.isBlank() ? "unknown" : address.trim();
    }
}
