package com.fitness.fitness_api.identity.security;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CorsPropertiesTest {

    @Test
    void normalizesOriginsAndRemovesDuplicates() {
        CorsProperties properties = new CorsProperties(List.of(
            "HTTPS://APP.EXAMPLE.COM/",
            "https://app.example.com",
            "http://localhost:5173"
        ));

        assertEquals(
            List.of("https://app.example.com", "http://localhost:5173"),
            properties.allowedOrigins()
        );
    }

    @Test
    void rejectsWildcardOrigins() {
        assertThrows(IllegalArgumentException.class,
            () -> new CorsProperties(List.of("*")));
        assertThrows(IllegalArgumentException.class,
            () -> new CorsProperties(List.of("https://*.example.com")));
    }

    @Test
    void rejectsPathsQueriesAndCredentialsInsteadOfTreatingThemAsOrigins() {
        assertThrows(IllegalArgumentException.class,
            () -> new CorsProperties(List.of("https://app.example.com/api")));
        assertThrows(IllegalArgumentException.class,
            () -> new CorsProperties(List.of("https://app.example.com?next=/home")));
        assertThrows(IllegalArgumentException.class,
            () -> new CorsProperties(List.of("https://user:password@app.example.com")));
    }

    @Test
    void emptyConfigurationDisablesCrossOriginAccess() {
        assertTrue(new CorsProperties(List.of(" ", "")).allowedOrigins().isEmpty());
        assertTrue(new CorsProperties(null).allowedOrigins().isEmpty());
    }
}
