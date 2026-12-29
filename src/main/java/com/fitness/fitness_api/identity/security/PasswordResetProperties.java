package com.fitness.fitness_api.identity.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;

@ConfigurationProperties(prefix = "security.password-reset")
public record PasswordResetProperties(
    Duration tokenTtl,
    String mailFrom,
    String resetUrl,
    String smtpHost
) {
    public PasswordResetProperties {
        tokenTtl = tokenTtl == null || tokenTtl.isNegative() || tokenTtl.isZero()
            || tokenTtl.compareTo(Duration.ofHours(2)) > 0
            ? Duration.ofMinutes(30) : tokenTtl;
    }

    public boolean hasDeliveryConfiguration() {
        if (smtpHost == null || smtpHost.isBlank()
                || mailFrom == null || mailFrom.isBlank()
                || resetUrl == null || resetUrl.isBlank()) {
            return false;
        }

        try {
            URI uri = URI.create(resetUrl);
            String scheme = uri.getScheme();
            return uri.getHost() != null
                && ("https".equalsIgnoreCase(scheme)
                    || "http".equalsIgnoreCase(scheme)
                    || "vigora".equalsIgnoreCase(scheme));
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
