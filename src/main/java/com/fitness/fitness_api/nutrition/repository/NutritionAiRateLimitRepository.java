package com.fitness.fitness_api.nutrition.repository;

import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Repository
public class NutritionAiRateLimitRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public NutritionAiRateLimitRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public int increment(UUID userId, Instant windowStartedAt) {
        jdbc.update("""
            INSERT INTO nutrition_ai_rate_limit_buckets(usuario_id, window_started_at, requests)
            VALUES(UUID_TO_BIN(:userId), :windowStartedAt, 1)
            ON DUPLICATE KEY UPDATE requests = requests + 1
            """, new MapSqlParameterSource()
            .addValue("userId", userId.toString())
            .addValue("windowStartedAt", Timestamp.from(windowStartedAt)));

        Integer requests = jdbc.queryForObject("""
            SELECT requests
            FROM nutrition_ai_rate_limit_buckets
            WHERE usuario_id = UUID_TO_BIN(:userId)
              AND window_started_at = :windowStartedAt
            """, new MapSqlParameterSource()
            .addValue("userId", userId.toString())
            .addValue("windowStartedAt", Timestamp.from(windowStartedAt)), Integer.class);

        return requests == null ? 0 : requests;
    }

    public int deleteExpired(Instant keepFrom) {
        return jdbc.update("""
            DELETE FROM nutrition_ai_rate_limit_buckets
            WHERE window_started_at < :keepFrom
            """, Map.of("keepFrom", Timestamp.from(keepFrom)));
    }
}
