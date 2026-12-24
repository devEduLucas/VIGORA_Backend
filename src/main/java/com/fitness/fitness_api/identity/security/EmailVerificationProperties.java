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
        tokenTtl = tokenTtl == null
                || tokenTtl.compareTo(Duration.ofMinutes(5)) < 0
                || tokenTtl.compareTo(Duration.ofHours(72)) > 0
            ? Duration.ofHours(24) : tokenTtl;
    }

    public boolean hasDeliveryConfiguration() {
        if (smtpHost == null || smtpHost.isBlank()
                || mailFrom == null || mailFrom.isBlank()
                || verificationUrl == null || verificationUrl.isBlank()) {
            return false;
        }

        try {
            URI uri = URI.create(verificationUrl);
            if (uri.getHost() == null || uri.getUserInfo() != null
                    || uri.getQuery() != null || uri.getFragment() != null) {
                return false;
            }
            if ("https".equalsIgnoreCase(uri.getScheme())) {
                return true;
            }
            return "http".equalsIgnoreCase(uri.getScheme())
                && ("localhost".equalsIgnoreCase(uri.getHost())
                    || "127.0.0.1".equals(uri.getHost()));
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }
}
