package com.fitness.fitness_api.identity.repository;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class PasswordResetRepository {

    private final JdbcTemplate jdbc;

    public PasswordResetRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public void issueForUser(UUID userId, String tokenHash, LocalDateTime expiresAt) {
        List<Integer> eligibleUsers = jdbc.query("""
            SELECT 1
            FROM usuarios
            WHERE id = UUID_TO_BIN(?)
              AND status = 'ATIVO'
              AND email_verificado_em IS NOT NULL
            FOR UPDATE
            """, (rs, rowNum) -> rs.getInt(1), userId.toString());
        if (eligibleUsers.isEmpty()) {
            return;
        }

        jdbc.update("""
            DELETE FROM password_reset_tokens
            WHERE expira_em < UTC_TIMESTAMP(6)
               OR (utilizado_em IS NOT NULL
                   AND utilizado_em < DATE_SUB(UTC_TIMESTAMP(6), INTERVAL 7 DAY))
            """);

        jdbc.update("""
            UPDATE password_reset_tokens
            SET utilizado_em = UTC_TIMESTAMP(6)
            WHERE usuario_id = UUID_TO_BIN(?)
              AND utilizado_em IS NULL
            """, userId.toString());

        jdbc.update("""
            INSERT INTO password_reset_tokens (id, usuario_id, hash_token, expira_em)
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), ?, ?)
            """, UUID.randomUUID().toString(), userId.toString(), tokenHash, Timestamp.valueOf(expiresAt));
    }

    @Transactional
    public Optional<PasswordResetToken> findByHashForUpdate(String tokenHash) {
        List<PasswordResetToken> tokens = jdbc.query("""
            SELECT
                BIN_TO_UUID(token.id) AS token_id,
                BIN_TO_UUID(token.usuario_id) AS usuario_id,
                token.expira_em,
                token.utilizado_em,
                usuario.status AS usuario_status,
                usuario.email_verificado_em
            FROM password_reset_tokens token
            JOIN usuarios usuario ON usuario.id = token.usuario_id
            WHERE token.hash_token = ?
            FOR UPDATE
            """, (rs, rowNum) -> new PasswordResetToken(
                UUID.fromString(rs.getString("token_id")),
                UUID.fromString(rs.getString("usuario_id")),
                rs.getTimestamp("expira_em").toLocalDateTime(),
                rs.getTimestamp("utilizado_em") == null
                    ? null : rs.getTimestamp("utilizado_em").toLocalDateTime(),
                rs.getString("usuario_status"),
                rs.getTimestamp("email_verificado_em") == null
                    ? null : rs.getTimestamp("email_verificado_em").toLocalDateTime()
            ), tokenHash);

        return tokens.stream().findFirst();
    }

    @Transactional
    public boolean updatePasswordAndRevokeSessions(UUID userId, String encodedPassword) {
        int updatedUsers = jdbc.update("""
            UPDATE usuarios
            SET senha_hash = ?, atualizado_em = UTC_TIMESTAMP(6)
            WHERE id = UUID_TO_BIN(?)
              AND status = 'ATIVO'
              AND email_verificado_em IS NOT NULL
            """, encodedPassword, userId.toString());

        if (updatedUsers != 1) {
            return false;
        }

        jdbc.update("""
            UPDATE password_reset_tokens
            SET utilizado_em = UTC_TIMESTAMP(6)
            WHERE usuario_id = UUID_TO_BIN(?)
              AND utilizado_em IS NULL
            """, userId.toString());

        jdbc.update("""
            UPDATE refresh_tokens
            SET revogado_em = UTC_TIMESTAMP(6)
            WHERE usuario_id = UUID_TO_BIN(?)
              AND revogado_em IS NULL
            """, userId.toString());

        return true;
    }

    public record PasswordResetToken(
        UUID id,
        UUID userId,
        LocalDateTime expiresAt,
        LocalDateTime usedAt,
        String userStatus,
        LocalDateTime emailVerifiedAt
    ) {
    }
}
