package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.security.GoogleAuthProperties;
import com.fitness.fitness_api.shared.api.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.stereotype.Component;

@Component
public class GoogleIdTokenVerifier {

    private static final String GOOGLE_ISSUER = "https://accounts.google.com";
    private static final String LEGACY_GOOGLE_ISSUER = "accounts.google.com";

    private final JwtDecoder decoder;
    private final GoogleAuthProperties properties;

    public GoogleIdTokenVerifier(
            @org.springframework.beans.factory.annotation.Qualifier("googleIdTokenDecoder") JwtDecoder decoder,
            GoogleAuthProperties properties) {
        this.decoder = decoder;
        this.properties = properties;
    }

    public VerifiedGoogleIdentity verify(String rawIdToken) {
        if (!properties.isConfigured()) {
            throw ApiException.serviceUnavailable(
                "GOOGLE_AUTH_UNAVAILABLE",
                "A autenticação com Google ainda não está configurada no servidor."
            );
        }

        final Jwt token;
        try {
            token = decoder.decode(rawIdToken);
        } catch (JwtException | IllegalArgumentException exception) {
            throw invalidToken();
        }

        String issuer = token.getIssuer() == null ? null : token.getIssuer().toString();
        if (!GOOGLE_ISSUER.equals(issuer) && !LEGACY_GOOGLE_ISSUER.equals(issuer)) {
            throw invalidToken();
        }

        boolean audienceMatches = token.getAudience() != null
            && token.getAudience().stream().anyMatch(properties.clientIds()::contains);
        if (!audienceMatches) {
            throw invalidToken();
        }

        String authorizedParty = token.getClaimAsString("azp");
        if (authorizedParty != null && !properties.clientIds().contains(authorizedParty)) {
            throw invalidToken();
        }

        String subject = token.getSubject();
        String email = token.getClaimAsString("email");
        if (subject == null || subject.isBlank() || email == null || email.isBlank()) {
            throw invalidToken();
        }

        if (!Boolean.TRUE.equals(token.getClaim("email_verified"))) {
            throw new ApiException(
                HttpStatus.FORBIDDEN,
                "GOOGLE_EMAIL_NOT_VERIFIED",
                "O Google não confirmou a propriedade deste endereço de e-mail."
            );
        }

        String displayName = token.getClaimAsString("name");
        return new VerifiedGoogleIdentity(subject, email.trim().toLowerCase(java.util.Locale.ROOT), displayName);
    }

    private static ApiException invalidToken() {
        return new ApiException(
            HttpStatus.UNAUTHORIZED,
            "INVALID_GOOGLE_ID_TOKEN",
            "Não foi possível validar sua autenticação com o Google. Tente novamente."
        );
    }

    public record VerifiedGoogleIdentity(String subject, String email, String name) {
    }
}
