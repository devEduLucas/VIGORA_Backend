-- V16 - One-time email verification for newly registered accounts.
-- Existing active accounts are grandfathered as verified; new registrations start as PENDENTE.
UPDATE usuarios
SET email_verificado_em = COALESCE(email_verificado_em, criado_em)
WHERE status = 'ATIVO';

CREATE TABLE email_verification_tokens (
    id BINARY(16) NOT NULL,
    usuario_id BINARY(16) NOT NULL,
    hash_token CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    expira_em DATETIME(6) NOT NULL,
    utilizado_em DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_email_verification_hash (hash_token),
    KEY idx_email_verification_user (usuario_id, criado_em),
    KEY idx_email_verification_expiration (expira_em),
    CONSTRAINT fk_email_verification_user
        FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
