package com.fitness.fitness_api.identity.repository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class EmailVerificationRepositoryIntegrationTest {

    @Autowired private EmailVerificationRepository repository;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @Transactional
    void resendInvalidatesPreviousTokenAndSuccessfulConfirmationActivatesAccountOnce() {
        UUID userId = createPendingUser("email-verification-reissue");
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        assertTrue(repository.issueForUser(userId, "a".repeat(64), now.plusHours(1)));
        assertTrue(repository.issueForUser(userId, "b".repeat(64), now.plusHours(1)));

        assertFalse(repository.consumeAndActivate("a".repeat(64), now));
        Integer oldTokenUsed = jdbc.queryForObject("""
            SELECT COUNT(*) FROM email_verification_tokens
            WHERE usuario_id = UUID_TO_BIN(?) AND hash_token = ? AND utilizado_em IS NOT NULL
            """, Integer.class, userId.toString(), "a".repeat(64));
        assertEquals(1, oldTokenUsed);

        assertTrue(repository.consumeAndActivate("b".repeat(64), now));
        assertFalse(repository.consumeAndActivate("b".repeat(64), now.plusSeconds(1)));

        var account = jdbc.queryForMap("""
            SELECT status, email_verificado_em
            FROM usuarios
            WHERE id = UUID_TO_BIN(?)
            """, userId.toString());
        assertEquals("ATIVO", account.get("status"));
        assertNotNull(account.get("email_verificado_em"));

        Integer activeTokens = jdbc.queryForObject("""
            SELECT COUNT(*) FROM email_verification_tokens
            WHERE usuario_id = UUID_TO_BIN(?) AND utilizado_em IS NULL
            """, Integer.class, userId.toString());
        assertEquals(0, activeTokens);
    }

    @Test
    @Transactional
    void expiredTokenCannotActivatePendingAccount() {
        UUID userId = createPendingUser("email-verification-expired");
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        assertTrue(repository.issueForUser(userId, "c".repeat(64), now.minusMinutes(1)));

        assertFalse(repository.consumeAndActivate("c".repeat(64), now));

        String status = jdbc.queryForObject(
            "SELECT status FROM usuarios WHERE id = UUID_TO_BIN(?)",
            String.class, userId.toString());
        assertEquals("PENDENTE", status);
    }

    @Test
    @Transactional
    void cleanupRemovesExpiredAndLongConsumedTokensButKeepsCurrentLinks() {
        UUID userId = createPendingUser("email-verification-cleanup");
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        insertToken(userId, "e".repeat(64), now.minusMinutes(1), null);
        insertToken(userId, "f".repeat(64), now.minusDays(8), now.minusDays(8));
        insertToken(userId, "1".repeat(64), now.plusHours(1), null);

        int removed = repository.deleteExpiredAndOldConsumed(now);

        assertEquals(2, removed);
        Integer remaining = jdbc.queryForObject("""
            SELECT COUNT(*) FROM email_verification_tokens
            WHERE usuario_id = UUID_TO_BIN(?)
            """, Integer.class, userId.toString());
        assertEquals(1, remaining);
        String remainingHash = jdbc.queryForObject("""
            SELECT hash_token FROM email_verification_tokens
            WHERE usuario_id = UUID_TO_BIN(?)
            """, String.class, userId.toString());
        assertEquals("1".repeat(64), remainingHash);
    }

    private void insertToken(UUID userId, String hash, LocalDateTime expiresAt, LocalDateTime usedAt) {
        jdbc.update("""
            INSERT INTO email_verification_tokens (id, usuario_id, hash_token, expira_em, utilizado_em)
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), ?, ?, ?)
            """, UUID.randomUUID().toString(), userId.toString(), hash,
            java.sql.Timestamp.valueOf(expiresAt),
            usedAt == null ? null : java.sql.Timestamp.valueOf(usedAt));
    }

    private UUID createPendingUser(String prefix) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO usuarios (id, nome_completo, email, senha_hash, status)
            VALUES (UUID_TO_BIN(?), 'Email Verification Test', ?, 'integration-test-hash', 'PENDENTE')
            """, id.toString(), prefix + "-" + id + "@vigora.invalid");
        return id;
    }
}
