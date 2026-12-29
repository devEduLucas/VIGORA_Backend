package com.fitness.fitness_api.identity.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.time.Duration;

@ConfigurationProperties(prefix = "security.email-verification")
public record EmailVerificationProperties(
    Duration tokenTtl,
    String mailFrom,
    String verificationUrl,
    String smtpHost
) {
    public EmailVerificationProperties {
        tokenTtl = tokenTtl == null || tokenTtl.isNegative() || tokenTtl.isZero()
            || tokenTtl.compareTo(Duration.ofHours(2)) > 0
            ? Duration.ofMinutes(30) : tokenTtl;
    }

    public boolean hasDeliveryConfiguration() {
        if (smtpHost == null || smtpHost.isBlank()
                || mailFrom == null || mailFrom.isBlank()
                || verificationUrl == null || verificationUrl.isBlank()) {
            return false;
        }

        try {
            URI uri = URI.create(verificationUrl);
            return uri.getHost() != null
                && (uri.getScheme() != null)
                && (uri.getScheme().equalsIgnoreCase("https")
                    || uri.getScheme().equalsIgnoreCase("http")
                    || uri.getScheme().equalsIgnoreCase("vigora"));
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
