-- V18 - Tokens temporários de confirmação de endereço de e-mail.
-- Apenas o SHA-256 do token é persistido; o token em texto puro só segue no link enviado ao usuário.

CREATE TABLE email_verification_tokens (
    id BINARY(16) NOT NULL,
    usuario_id BINARY(16) NOT NULL,
    hash_token CHAR(64) NOT NULL,
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    expira_em DATETIME(6) NOT NULL,
    utilizado_em DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_email_verification_hash (hash_token),
    KEY idx_email_verification_usuario (usuario_id),
    KEY idx_email_verification_expiracao (expira_em),
    CONSTRAINT fk_email_verification_usuario
        FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;
