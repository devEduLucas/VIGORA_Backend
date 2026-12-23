package com.fitness.fitness_api.identity.repository;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Timestamp;
import java.time.Instant;

@Repository
public class AuthRateLimitRepository {
    private final NamedParameterJdbcTemplate jdbc;

    public AuthRateLimitRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public int increment(String scope, String subjectHash, Instant windowStart, int maximumAttempts) {
        jdbc.update("""
            INSERT INTO auth_rate_limit_buckets (
                scope, subject_hash, window_started_at, attempts, last_attempt_at
            )
            VALUES (:scope, :subjectHash, :windowStart, 1, UTC_TIMESTAMP(6))
            ON DUPLICATE KEY UPDATE
                attempts = LEAST(attempts + 1, :attemptCap),
                last_attempt_at = UTC_TIMESTAMP(6)
            """, new MapSqlParameterSource()
            .addValue("scope", scope)
            .addValue("subjectHash", subjectHash)
            .addValue("windowStart", Timestamp.from(windowStart))
            .addValue("attemptCap", maximumAttempts + 1));

        return jdbc.queryForObject("""
            SELECT attempts
            FROM auth_rate_limit_buckets
            WHERE scope = :scope
              AND subject_hash = :subjectHash
              AND window_started_at = :windowStart
            """, new MapSqlParameterSource()
            .addValue("scope", scope)
            .addValue("subjectHash", subjectHash)
            .addValue("windowStart", Timestamp.from(windowStart)), Integer.class);
    }

    @Transactional
    public int deleteOlderThan(Instant cutoff) {
        return jdbc.update("""
            DELETE FROM auth_rate_limit_buckets
            WHERE window_started_at < :cutoff
            """, new MapSqlParameterSource().addValue("cutoff", Timestamp.from(cutoff)));
    }
}
