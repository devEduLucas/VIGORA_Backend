package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.domain.Usuario;
import com.fitness.fitness_api.identity.domain.UsuarioStatus;
import com.fitness.fitness_api.identity.security.GoogleAuthProperties;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class GoogleIdTokenVerifierTest {

    private static final String WEB_CLIENT_ID = "vigora-web.apps.googleusercontent.com";
    private static final String ANDROID_CLIENT_ID = "vigora-android.apps.googleusercontent.com";

    @Test
    void acceptsSignedTokenWithConfiguredAudienceAndVerifiedEmail() {
        JwtDecoder decoder = mock(JwtDecoder.class);
        when(decoder.decode("signed-id-token")).thenReturn(jwt(
            List.of(WEB_CLIENT_ID), ANDROID_CLIENT_ID, true, "https://accounts.google.com"
        ));
        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier(
            decoder, new GoogleAuthProperties(List.of(WEB_CLIENT_ID, ANDROID_CLIENT_ID))
        );

        GoogleIdTokenVerifier.VerifiedGoogleIdentity identity = verifier.verify("signed-id-token");

        assertEquals("google-subject-123", identity.subject());
        assertEquals("person@example.com", identity.email());
        assertEquals("Person Example", identity.name());
    }

    @Test
    void rejectsTokenWithAnUnconfiguredAudience() {
        JwtDecoder decoder = mock(JwtDecoder.class);
        when(decoder.decode("signed-id-token")).thenReturn(jwt(
            List.of("other-client.apps.googleusercontent.com"), null, true, "https://accounts.google.com"
        ));
        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier(
            decoder, new GoogleAuthProperties(List.of(WEB_CLIENT_ID))
        );

        var exception = assertThrows(
            com.fitness.fitness_api.shared.api.ApiException.class,
            () -> verifier.verify("signed-id-token")
        );

        assertEquals("INVALID_GOOGLE_ID_TOKEN", exception.getCode());
    }

    @Test
    void rejectsGoogleIdentityWhenEmailIsNotVerified() {
        JwtDecoder decoder = mock(JwtDecoder.class);
        when(decoder.decode("signed-id-token")).thenReturn(jwt(
            List.of(WEB_CLIENT_ID), null, false, "https://accounts.google.com"
        ));
        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier(
            decoder, new GoogleAuthProperties(List.of(WEB_CLIENT_ID))
        );

        var exception = assertThrows(
            com.fitness.fitness_api.shared.api.ApiException.class,
            () -> verifier.verify("signed-id-token")
        );

        assertEquals("GOOGLE_EMAIL_NOT_VERIFIED", exception.getCode());
    }

    @Test
    void failsClosedWhenGoogleClientIdsAreNotConfigured() {
        JwtDecoder decoder = mock(JwtDecoder.class);
        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier(
            decoder, new GoogleAuthProperties(List.of())
        );

        var exception = assertThrows(
            com.fitness.fitness_api.shared.api.ApiException.class,
            () -> verifier.verify("signed-id-token")
        );

        assertEquals("GOOGLE_AUTH_UNAVAILABLE", exception.getCode());
        verifyNoInteractions(decoder);
    }

    private static Jwt jwt(List<String> audience, String authorizedParty, boolean emailVerified, String issuer) {
        Jwt.Builder builder = Jwt.withTokenValue("verified-test-token")
            .header("alg", "RS256")
            .issuer(issuer)
            .subject("google-subject-123")
            .audience(audience)
            .issuedAt(Instant.now())
            .expiresAt(Instant.now().plusSeconds(300))
            .claim("email", "Person@Example.com")
            .claim("email_verified", emailVerified)
            .claim("name", "Person Example");
        if (authorizedParty != null) builder.claim("azp", authorizedParty);
        return builder.build();
    }
}
