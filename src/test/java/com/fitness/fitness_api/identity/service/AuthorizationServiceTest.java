package com.fitness.fitness_api.identity.service;

import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AuthorizationServiceTest {

    private final AuthorizationService authorizationService = new AuthorizationService();

    @Test
    void allowsAnAssignedPermission() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
            "user", null, List.of(new SimpleGrantedAuthority("WORKOUT_READ"))
        );

        assertTrue(authorizationService.hasPermission(authentication, "WORKOUT_READ"));
        assertDoesNotThrow(() ->
            authorizationService.requirePermission(authentication, "WORKOUT_READ")
        );
    }

    @Test
    void deniesAnUnassignedPermission() {
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
            "user", null, List.of(new SimpleGrantedAuthority("WORKOUT_READ"))
        );

        assertFalse(authorizationService.hasPermission(authentication, "WORKOUT_WRITE"));
        assertThrows(AccessDeniedException.class, () ->
            authorizationService.requirePermission(authentication, "WORKOUT_WRITE")
        );
    }

    @Test
    void deniesAnonymousAuthentication() {
        assertFalse(authorizationService.hasPermission(null, "WORKOUT_READ"));
    }
}
