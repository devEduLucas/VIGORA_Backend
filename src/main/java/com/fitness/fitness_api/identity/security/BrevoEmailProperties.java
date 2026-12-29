package com.fitness.fitness_api.identity.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "brevo")
public record BrevoEmailProperties(
    String apiKey,
    String senderName
) {
    public BrevoEmailProperties {
        apiKey = apiKey == null ? "" : apiKey.trim();
        senderName = senderName == null || senderName.isBlank() ? "VIGORA" : senderName.trim();
    }

    public boolean isConfigured() {
        return !apiKey.isBlank();
    }
}
