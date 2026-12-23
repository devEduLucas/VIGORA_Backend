-- V1 - Identidade, perfil, permissões, consentimentos e dados físicos.
-- IDs UUID em BINARY(16). Gere os UUIDs na aplicação; o app mobile também poderá gerá-los offline.

CREATE TABLE usuarios (
    id BINARY(16) NOT NULL,
    nome_completo VARCHAR(160) NOT NULL,
    email VARCHAR(254) NOT NULL,
    senha_hash VARCHAR(255) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ATIVO',
    fuso_horario VARCHAR(64) NOT NULL DEFAULT 'America/Sao_Paulo',
    email_verificado_em DATETIME(6) NULL,
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    atualizado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    excluido_em DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_usuarios_email (email),
    KEY idx_usuarios_status (status),
    CONSTRAINT chk_usuarios_status CHECK (status IN ('PENDENTE', 'ATIVO', 'BLOQUEADO', 'EXCLUIDO'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE perfis (
    usuario_id BINARY(16) NOT NULL,
    data_nascimento DATE NULL,
    altura_cm DECIMAL(5,2) NULL,
    nivel_atividade VARCHAR(30) NULL,
    preferencias JSON NULL,
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    atualizado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (usuario_id),
    CONSTRAINT fk_perfis_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT chk_perfis_altura CHECK (altura_cm IS NULL OR (altura_cm >= 50 AND altura_cm <= 300)),
    CONSTRAINT chk_perfis_atividade CHECK (nivel_atividade IS NULL OR nivel_atividade IN ('SEDENTARIO', 'LEVE', 'MODERADO', 'ALTO', 'MUITO_ALTO'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE papeis (
    id BINARY(16) NOT NULL,
    codigo VARCHAR(40) NOT NULL,
    descricao VARCHAR(120) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_papeis_codigo (codigo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE usuario_papeis (
    usuario_id BINARY(16) NOT NULL,
    papel_id BINARY(16) NOT NULL,
    atribuido_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (usuario_id, papel_id),
    CONSTRAINT fk_usuario_papeis_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT fk_usuario_papeis_papel FOREIGN KEY (papel_id) REFERENCES papeis (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE refresh_tokens (
    id BINARY(16) NOT NULL,
    usuario_id BINARY(16) NOT NULL,
    hash_token CHAR(64) NOT NULL,
    familia_id BINARY(16) NOT NULL,
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    expira_em DATETIME(6) NOT NULL,
    revogado_em DATETIME(6) NULL,
    substituido_por_id BINARY(16) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_refresh_tokens_hash (hash_token),
    KEY idx_refresh_tokens_usuario (usuario_id),
    KEY idx_refresh_tokens_familia (familia_id),
    CONSTRAINT fk_refresh_tokens_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT fk_refresh_tokens_substituto FOREIGN KEY (substituido_por_id) REFERENCES refresh_tokens (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE password_reset_tokens (
    id BINARY(16) NOT NULL,
    usuario_id BINARY(16) NOT NULL,
    hash_token CHAR(64) NOT NULL,
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    expira_em DATETIME(6) NOT NULL,
    utilizado_em DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_password_reset_hash (hash_token),
    KEY idx_password_reset_usuario (usuario_id),
    CONSTRAINT fk_password_reset_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE consentimentos_usuario (
    id BINARY(16) NOT NULL,
    usuario_id BINARY(16) NOT NULL,
    tipo_consentimento VARCHAR(60) NOT NULL,
    versao_termo VARCHAR(40) NOT NULL,
    finalidade VARCHAR(255) NOT NULL,
    aceito BOOLEAN NOT NULL,
    aceito_em DATETIME(6) NULL,
    revogado_em DATETIME(6) NULL,
    origem VARCHAR(40) NOT NULL DEFAULT 'APLICATIVO',
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_consentimentos_usuario_tipo (usuario_id, tipo_consentimento, criado_em),
    CONSTRAINT fk_consentimentos_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE objetivos_usuario (
    id BINARY(16) NOT NULL,
    usuario_id BINARY(16) NOT NULL,
    categoria VARCHAR(30) NOT NULL,
    tipo_objetivo VARCHAR(40) NOT NULL,
    descricao VARCHAR(500) NULL,
    inicio_em DATE NOT NULL,
    fim_em DATE NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ATIVO',
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    atualizado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_objetivos_usuario_status (usuario_id, status),
    CONSTRAINT fk_objetivos_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT chk_objetivos_categoria CHECK (categoria IN ('TREINAMENTO', 'NUTRICAO', 'GERAL')),
    CONSTRAINT chk_objetivos_status CHECK (status IN ('ATIVO', 'CONCLUIDO', 'CANCELADO')),
    CONSTRAINT chk_objetivos_periodo CHECK (fim_em IS NULL OR fim_em >= inicio_em)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE medidas_corporais (
    id BINARY(16) NOT NULL,
    usuario_id BINARY(16) NOT NULL,
    medido_em DATETIME(6) NOT NULL,
    peso_kg DECIMAL(6,2) NULL,
    percentual_gordura DECIMAL(5,2) NULL,
    cintura_cm DECIMAL(6,2) NULL,
    quadril_cm DECIMAL(6,2) NULL,
    braco_cm DECIMAL(6,2) NULL,
    coxa_cm DECIMAL(6,2) NULL,
    observacoes VARCHAR(500) NULL,
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_medidas_usuario_data (usuario_id, medido_em),
    CONSTRAINT fk_medidas_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT chk_medidas_peso CHECK (peso_kg IS NULL OR (peso_kg > 0 AND peso_kg <= 500)),
    CONSTRAINT chk_medidas_gordura CHECK (percentual_gordura IS NULL OR (percentual_gordura >= 0 AND percentual_gordura <= 100))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE restricoes_alimentares (
    id BINARY(16) NOT NULL,
    usuario_id BINARY(16) NOT NULL,
    tipo VARCHAR(30) NOT NULL,
    descricao VARCHAR(180) NOT NULL,
    observacoes VARCHAR(500) NULL,
    declarada_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_restricoes_usuario (usuario_id),
    CONSTRAINT fk_restricoes_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT chk_restricoes_tipo CHECK (tipo IN ('ALERGIA', 'INTOLERANCIA', 'RESTRICAO', 'PREFERENCIA'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE solicitacoes_exportacao_dados (
    id BINARY(16) NOT NULL,
    usuario_id BINARY(16) NOT NULL,
    status VARCHAR(24) NOT NULL DEFAULT 'SOLICITADA',
    solicitada_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    concluida_em DATETIME(6) NULL,
    chave_arquivo_temporario VARCHAR(500) NULL,
    expira_em DATETIME(6) NULL,
    PRIMARY KEY (id),
    KEY idx_exportacoes_usuario_status (usuario_id, status),
    CONSTRAINT fk_exportacoes_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT chk_exportacoes_status CHECK (status IN ('SOLICITADA', 'EM_PROCESSAMENTO', 'CONCLUIDA', 'FALHOU', 'CANCELADA'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE solicitacoes_exclusao_conta (
    id BINARY(16) NOT NULL,
    usuario_id BINARY(16) NULL COMMENT 'Pode ser desvinculado após a exclusão definitiva da conta',
    status VARCHAR(24) NOT NULL DEFAULT 'SOLICITADA',
    solicitada_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    concluida_em DATETIME(6) NULL,
    observacao_interna VARCHAR(500) NULL,
    PRIMARY KEY (id),
    KEY idx_exclusao_usuario_status (usuario_id, status),
    CONSTRAINT fk_exclusao_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE SET NULL,
    CONSTRAINT chk_exclusao_status CHECK (status IN ('SOLICITADA', 'EM_PROCESSAMENTO', 'CONCLUIDA', 'CANCELADA'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO papeis (id, codigo, descricao) VALUES
    (UUID_TO_BIN('10000000-0000-4000-8000-000000000001'), 'USER', 'Usuário padrão'),
    (UUID_TO_BIN('10000000-0000-4000-8000-000000000002'), 'ADMIN', 'Administrador');