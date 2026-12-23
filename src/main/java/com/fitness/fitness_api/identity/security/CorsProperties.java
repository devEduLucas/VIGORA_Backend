package com.fitness.fitness_api.identity.security;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.net.URI;
import java.util.List;
import java.util.Locale;

@ConfigurationProperties(prefix = "security.cors")
public record CorsProperties(List<String> allowedOrigins) {
    public CorsProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : allowedOrigins.stream()
            .filter(origin -> origin != null && !origin.isBlank())
            .map(String::trim)
            .map(CorsProperties::normalizeExactOrigin)
            .distinct()
            .toList();
    }

    private static String normalizeExactOrigin(String value) {
        if (value.contains("*")) {
            throw new IllegalArgumentException("CORS origins must be explicit; wildcard origins are not allowed.");
        }

        final URI uri;
        try {
            uri = URI.create(value);
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Invalid CORS origin: " + value, exception);
        }

        String scheme = uri.getScheme();
        if (uri.getHost() == null
                || scheme == null
                || !("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme))
                || uri.getRawUserInfo() != null
                || uri.getRawQuery() != null
                || uri.getRawFragment() != null
                || (uri.getRawPath() != null && !uri.getRawPath().isEmpty() && !"/".equals(uri.getRawPath()))
                || uri.getPort() == 0
                || uri.getPort() > 65535) {
            throw new IllegalArgumentException(
                "CORS origins must contain only an HTTP(S) scheme, host and optional valid port."
            );
        }

        return scheme.toLowerCase(Locale.ROOT) + "://"
            + uri.getHost().toLowerCase(Locale.ROOT)
            + (uri.getPort() < 0 ? "" : ":" + uri.getPort());
    }
}
