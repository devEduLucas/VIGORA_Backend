-- V15 - Shared, bounded-window rate limiting for authentication endpoints.
-- Only keyed HMAC hashes are stored; account identifiers and client addresses are never persisted.
CREATE TABLE auth_rate_limit_buckets (
    scope VARCHAR(32) NOT NULL,
    subject_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    window_started_at DATETIME(6) NOT NULL,
    attempts INT UNSIGNED NOT NULL DEFAULT 0,
    last_attempt_at DATETIME(6) NOT NULL,
    PRIMARY KEY (scope, subject_hash, window_started_at),
    KEY idx_auth_rate_limit_cleanup (window_started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
