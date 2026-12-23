package com.fitness.fitness_api.identity.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;

@ConfigurationProperties(prefix = "security.password-reset")
public record PasswordResetProperties(
    Duration tokenTtl,
    String mailFrom,
    String resetUrl
) {
    public PasswordResetProperties {
        tokenTtl = tokenTtl == null || tokenTtl.isNegative() || tokenTtl.isZero()
            || tokenTtl.compareTo(Duration.ofHours(2)) > 0
            ? Duration.ofMinutes(30) : tokenTtl;
    }

    public boolean hasDeliveryConfiguration() {
        if (mailFrom == null || mailFrom.isBlank() || resetUrl == null || resetUrl.isBlank()) {
            return false;
        }

        try {
            URI uri = URI.create(resetUrl);
            return uri.getHost() != null
                && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()));
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
