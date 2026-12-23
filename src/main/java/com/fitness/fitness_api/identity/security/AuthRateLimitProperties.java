package com.fitness.fitness_api.identity.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

@ConfigurationProperties(prefix = "security.rate-limit")
public record AuthRateLimitProperties(
    Duration loginWindow,
    int loginPerIp,
    int loginPerAccountIp,
    Duration registrationWindow,
    int registrationPerIp,
    Duration refreshWindow,
    int refreshPerIp,
    Duration cleanupRetention,
    boolean trustForwardedFor
) {
    public AuthRateLimitProperties {
        loginWindow = positive(loginWindow, Duration.ofMinutes(15));
        loginPerIp = positive(loginPerIp, 60);
        loginPerAccountIp = positive(loginPerAccountIp, 5);
        registrationWindow = positive(registrationWindow, Duration.ofHours(1));
        registrationPerIp = positive(registrationPerIp, 5);
        refreshWindow = positive(refreshWindow, Duration.ofMinutes(15));
        refreshPerIp = positive(refreshPerIp, 30);
        cleanupRetention = positive(cleanupRetention, Duration.ofHours(24));
        if (loginPerIp > 1_000_000 || loginPerAccountIp > 1_000_000
                || registrationPerIp > 1_000_000 || refreshPerIp > 1_000_000) {
            throw new IllegalArgumentException("Auth rate limits must not exceed 1,000,000 attempts.");
        }
    }

    private static Duration positive(Duration value, Duration fallback) {
        return value == null || value.isZero() || value.isNegative() ? fallback : value;
    }

    private static int positive(int value, int fallback) {
        return value <= 0 ? fallback : value;
    }
}
