package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.domain.RefreshToken;
import com.fitness.fitness_api.identity.domain.Usuario;
import com.fitness.fitness_api.identity.exception.IdentityExceptions.InvalidRefreshTokenException;
import com.fitness.fitness_api.identity.repository.RefreshTokenRepository;
import com.fitness.fitness_api.identity.security.JwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RefreshTokenService {

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final RefreshTokenRepository refreshTokenRepository;
    private final JwtProperties properties;

    @Transactional
    public String issue(Usuario usuario) {
        if (!usuario.estaAutenticavel()) {
            throw new InvalidRefreshTokenException();
        }

        String rawToken = generateOpaqueToken();
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        refreshTokenRepository.save(new RefreshToken(
            usuario,
            hash(rawToken),
            UUID.randomUUID(),
            now,
            now.plus(properties.refreshTokenTtl())
        ));

        return rawToken;
    }

    @Transactional(noRollbackFor = InvalidRefreshTokenException.class)
    public RotatedRefreshToken rotate(String rawToken) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        RefreshToken current = refreshTokenRepository.findByHashTokenForUpdate(hash(rawToken))
            .orElseThrow(InvalidRefreshTokenException::new);

        if (current.getRevogadoEm() != null) {
            revokeFamily(current.getFamiliaId(), now);
            throw new InvalidRefreshTokenException();
        }

        if (!current.getExpiraEm().isAfter(now)
                || !current.getUsuario().estaAutenticavel()) {
            revokeFamily(current.getFamiliaId(), now);
            throw new InvalidRefreshTokenException();
        }

        String replacementRawToken = generateOpaqueToken();
        RefreshToken replacement = new RefreshToken(
            current.getUsuario(),
            hash(replacementRawToken),
            current.getFamiliaId(),
            now,
            now.plus(properties.refreshTokenTtl())
        );

        refreshTokenRepository.save(replacement);
        current.setRevogadoEm(now);
        current.setSubstituidoPor(replacement);
        refreshTokenRepository.save(current);

        return new RotatedRefreshToken(current.getUsuario(), replacementRawToken);
    }

    @Transactional
    public void revoke(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }

        refreshTokenRepository.findByHashTokenForUpdate(hash(rawToken))
            .ifPresent(token -> revokeFamily(token.getFamiliaId(), LocalDateTime.now(ZoneOffset.UTC)));
    }

    private void revokeFamily(UUID familyId, LocalDateTime revokedAt) {
        refreshTokenRepository.findByFamiliaIdForUpdate(familyId)
            .forEach(token -> {
                if (token.getRevogadoEm() == null) {
                    token.setRevogadoEm(revokedAt);
                    refreshTokenRepository.save(token);
                }
            });
    }

    private String generateOpaqueToken() {
        byte[] bytes = new byte[64];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }

    public record RotatedRefreshToken(Usuario usuario, String rawToken) {
    }
}
