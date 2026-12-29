-- V17 - Hourly per-user limit for external Gemini analysis calls.
CREATE TABLE nutrition_ai_rate_limit_buckets (
    usuario_id BINARY(16) NOT NULL,
    window_started_at DATETIME(6) NOT NULL,
    requests INT UNSIGNED NOT NULL DEFAULT 0,
    PRIMARY KEY (usuario_id, window_started_at),
    KEY idx_nutrition_ai_rate_limit_cleanup (window_started_at),
    CONSTRAINT fk_nutrition_ai_rate_limit_user
        FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
