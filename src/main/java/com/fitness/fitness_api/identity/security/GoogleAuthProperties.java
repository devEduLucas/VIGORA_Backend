package com.fitness.fitness_api.identity.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@ConfigurationProperties(prefix = "security.google")
public record GoogleAuthProperties(List<String> clientIds) {

    public GoogleAuthProperties {
        clientIds = clientIds == null
            ? List.of()
            : clientIds.stream()
                .filter(value -> value != null && !value.isBlank())
                .map(String::trim)
                .distinct()
                .toList();
    }

    public boolean isConfigured() {
        return !clientIds.isEmpty();
    }
}
