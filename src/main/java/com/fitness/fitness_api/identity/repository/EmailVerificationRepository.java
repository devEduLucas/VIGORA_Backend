package com.fitness.fitness_api.identity.repository;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
public class EmailVerificationRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public EmailVerificationRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public Optional<VerificationRecipient> findPendingRecipient(String normalizedEmail) {
        List<VerificationRecipient> rows = jdbc.query("""
            SELECT BIN_TO_UUID(id) id, email
            FROM usuarios
            WHERE email = :email
              AND status = 'PENDENTE'
              AND email_verificado_em IS NULL
            FOR UPDATE
            """, Map.of("email", normalizedEmail),
            (rs, row) -> new VerificationRecipient(
                UUID.fromString(rs.getString("id")),
                rs.getString("email")
            ));
        return rows.stream().findFirst();
    }

    @Transactional
    public boolean issueForUser(UUID userId, String tokenHash, LocalDateTime expiresAt) {
        List<Integer> pendingUsers = jdbc.query("""
            SELECT 1
            FROM usuarios
            WHERE id = UUID_TO_BIN(:userId)
              AND status = 'PENDENTE'
              AND email_verificado_em IS NULL
            FOR UPDATE
            """, Map.of("userId", userId.toString()), (rs, row) -> rs.getInt(1));
        if (pendingUsers.isEmpty()) {
            return false;
        }

        jdbc.update("""
            UPDATE email_verification_tokens
            SET utilizado_em = UTC_TIMESTAMP(6)
            WHERE usuario_id = UUID_TO_BIN(:userId)
              AND utilizado_em IS NULL
            """, Map.of("userId", userId.toString()));

        jdbc.update("""
            DELETE FROM email_verification_tokens
            WHERE usuario_id = UUID_TO_BIN(:userId)
              AND (expira_em < UTC_TIMESTAMP(6)
                   OR (utilizado_em IS NOT NULL
                       AND utilizado_em < DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 7 DAY)))
            """, Map.of("userId", userId.toString()));

        jdbc.update("""
            INSERT INTO email_verification_tokens (id, usuario_id, hash_token, expira_em)
            VALUES (UUID_TO_BIN(:id), UUID_TO_BIN(:userId), :hash, :expiresAt)
            """, new MapSqlParameterSource()
            .addValue("id", UUID.randomUUID().toString())
            .addValue("userId", userId.toString())
            .addValue("hash", tokenHash)
            .addValue("expiresAt", Timestamp.valueOf(expiresAt)));

        return true;
    }

    @Transactional
    public boolean consumeAndActivate(String tokenHash, LocalDateTime now) {
        List<VerificationToken> tokens = jdbc.query("""
            SELECT BIN_TO_UUID(token.id) token_id,
                   BIN_TO_UUID(token.usuario_id) user_id,
                   token.expira_em,
                   token.utilizado_em,
                   usuario.status user_status,
                   usuario.email_verificado_em
            FROM email_verification_tokens token
            JOIN usuarios usuario ON usuario.id = token.usuario_id
            WHERE token.hash_token = :hash
            FOR UPDATE
            """, Map.of("hash", tokenHash), (rs, row) -> new VerificationToken(
                UUID.fromString(rs.getString("token_id")),
                UUID.fromString(rs.getString("user_id")),
                rs.getTimestamp("expira_em").toLocalDateTime(),
                rs.getTimestamp("utilizado_em") == null
                    ? null : rs.getTimestamp("utilizado_em").toLocalDateTime(),
                rs.getString("user_status"),
                rs.getTimestamp("email_verificado_em") == null
                    ? null : rs.getTimestamp("email_verificado_em").toLocalDateTime()
            ));

        if (tokens.isEmpty()) {
            return false;
        }

        VerificationToken token = tokens.getFirst();
        if (token.usedAt() != null
                || !token.expiresAt().isAfter(now)
                || !"PENDENTE".equals(token.userStatus())
                || token.emailVerifiedAt() != null) {
            return false;
        }

        int activated = jdbc.update("""
            UPDATE usuarios
            SET status = 'ATIVO',
                email_verificado_em = UTC_TIMESTAMP(6),
                atualizado_em = UTC_TIMESTAMP(6)
            WHERE id = UUID_TO_BIN(:userId)
              AND status = 'PENDENTE'
              AND email_verificado_em IS NULL
            """, Map.of("userId", token.userId().toString()));

        if (activated != 1) {
            return false;
        }

        jdbc.update("""
            UPDATE email_verification_tokens
            SET utilizado_em = UTC_TIMESTAMP(6)
            WHERE usuario_id = UUID_TO_BIN(:userId)
              AND utilizado_em IS NULL
            """, Map.of("userId", token.userId().toString()));

        return true;
    }

    @Transactional
    public int deleteExpiredAndOldConsumed(LocalDateTime now) {
        return jdbc.update("""
            DELETE FROM email_verification_tokens
            WHERE expira_em <= :now
               OR (utilizado_em IS NOT NULL
                   AND utilizado_em <= DATE_SUB(:now, INTERVAL 7 DAY))
            """, Map.of("now", Timestamp.valueOf(now)));
    }

    public record VerificationRecipient(UUID userId, String email) {
    }

    private record VerificationToken(
        UUID id,
        UUID userId,
        LocalDateTime expiresAt,
        LocalDateTime usedAt,
        String userStatus,
        LocalDateTime emailVerifiedAt
    ) {
    }
}
