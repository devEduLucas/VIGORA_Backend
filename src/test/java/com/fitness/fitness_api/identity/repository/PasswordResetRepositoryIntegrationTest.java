package com.fitness.fitness_api.identity.repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class PasswordResetRepositoryIntegrationTest {

    @Autowired private PasswordResetRepository repository;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @Transactional
    void persistsOnlyTokenFingerprintAndInvalidatesOlderOutstandingLinks() {
        UUID userId = createUser();
        String oldHash = "a".repeat(64);
        String rawToken = "do-not-store-this-raw-token";
        String currentHash = sha256(rawToken);

        repository.issueForUser(userId, oldHash, LocalDateTime.now(ZoneOffset.UTC).plusMinutes(30));
        repository.issueForUser(userId, currentHash, LocalDateTime.now(ZoneOffset.UTC).plusMinutes(30));

        Integer active = jdbc.queryForObject("""
            SELECT COUNT(*) FROM password_reset_tokens
            WHERE usuario_id = UUID_TO_BIN(?)
              AND utilizado_em IS NULL
            """, Integer.class, userId.toString());
        Integer rawTokenRows = jdbc.queryForObject(
            "SELECT COUNT(*) FROM password_reset_tokens WHERE hash_token = ?",
            Integer.class, rawToken);
        Integer currentFingerprintRows = jdbc.queryForObject(
            "SELECT COUNT(*) FROM password_reset_tokens WHERE hash_token = ?",
            Integer.class, currentHash);

        assertEquals(1, active);
        assertEquals(0, rawTokenRows);
        assertEquals(1, currentFingerprintRows);
    }

    @Test
    @Transactional
    void passwordResetRevokesRefreshTokensAndConsumesOutstandingResetLinks() {
        UUID userId = createUser();
        String tokenHash = "b".repeat(64);
        repository.issueForUser(userId, tokenHash, LocalDateTime.now(ZoneOffset.UTC).plusMinutes(30));

        UUID refreshId = UUID.randomUUID();
        UUID familyId = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO refresh_tokens (id, usuario_id, hash_token, familia_id, expira_em)
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), ?, UUID_TO_BIN(?),
                    DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 30 DAY))
            """, refreshId.toString(), userId.toString(), "c".repeat(64), familyId.toString());

        assertTrue(repository.updatePasswordAndRevokeSessions(userId, "$2a$12$replacement-password-hash"));

        String storedPassword = jdbc.queryForObject(
            "SELECT senha_hash FROM usuarios WHERE id = UUID_TO_BIN(?)",
            String.class, userId.toString());
        Integer usedResetTokens = jdbc.queryForObject("""
            SELECT COUNT(*) FROM password_reset_tokens
            WHERE usuario_id = UUID_TO_BIN(?) AND utilizado_em IS NOT NULL
            """, Integer.class, userId.toString());
        Integer revokedRefreshTokens = jdbc.queryForObject("""
            SELECT COUNT(*) FROM refresh_tokens
            WHERE usuario_id = UUID_TO_BIN(?) AND revogado_em IS NOT NULL
            """, Integer.class, userId.toString());

        assertEquals("$2a$12$replacement-password-hash", storedPassword);
        assertEquals(1, usedResetTokens);
        assertEquals(1, revokedRefreshTokens);
    }

    @Test
    @Transactional
    void doesNotIssueOrApplyPasswordResetForAnUnverifiedAccount() {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO usuarios (id, nome_completo, email, senha_hash, status)
            VALUES (UUID_TO_BIN(?), 'Unverified Password Reset', ?, 'old-test-hash', 'ATIVO')
            """, id.toString(), "unverified-password-reset-" + id + "@vigora.invalid");

        repository.issueForUser(id, "d".repeat(64), LocalDateTime.now(ZoneOffset.UTC).plusMinutes(30));

        Integer tokens = jdbc.queryForObject(
            "SELECT COUNT(*) FROM password_reset_tokens WHERE usuario_id = UUID_TO_BIN(?)",
            Integer.class, id.toString());
        assertEquals(0, tokens);
        assertFalse(repository.updatePasswordAndRevokeSessions(id, "$2a$12$must-not-be-applied"));
    }

    private UUID createUser() {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO usuarios (id, nome_completo, email, senha_hash, status, email_verificado_em)
            VALUES (UUID_TO_BIN(?), 'Password Reset Integration', ?, 'old-test-hash', 'ATIVO', CURRENT_TIMESTAMP(6))
            """, id.toString(), "password-reset-" + id + "@vigora.invalid");
        return id;
    }

    private static String sha256(String token) {
        try {
            return HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8))
            );
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}
