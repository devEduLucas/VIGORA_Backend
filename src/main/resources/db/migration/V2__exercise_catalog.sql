-- V2 - Catálogo oficial e personalizado de exercícios, variações, equipamentos, músculos e mídias.

CREATE TABLE grupos_musculares (
    id BINARY(16) NOT NULL,
    codigo VARCHAR(60) NOT NULL,
    nome VARCHAR(100) NOT NULL,
    regiao VARCHAR(40) NULL,
    grupo_pai_id BINARY(16) NULL,
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_grupos_musculares_codigo (codigo),
    CONSTRAINT fk_grupos_musculares_pai FOREIGN KEY (grupo_pai_id) REFERENCES grupos_musculares (id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE equipamentos (
    id BINARY(16) NOT NULL,
    codigo VARCHAR(60) NOT NULL,
    nome VARCHAR(120) NOT NULL,
    categoria VARCHAR(50) NULL,
    descricao VARCHAR(500) NULL,
    ativo BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    UNIQUE KEY uk_equipamentos_codigo (codigo),
    KEY idx_equipamentos_nome (nome)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE exercicios (
    id BINARY(16) NOT NULL,
    proprietario_usuario_id BINARY(16) NULL COMMENT 'NULL representa exercício oficial do catálogo global',
    proprietario_escopo_id BINARY(16) GENERATED ALWAYS AS (COALESCE(proprietario_usuario_id, X'00000000000000000000000000000000')) VIRTUAL,
    codigo_oficial VARCHAR(80) NULL,
    nome VARCHAR(160) NOT NULL,
    slug VARCHAR(180) NOT NULL,
    descricao TEXT NULL,
    categoria VARCHAR(40) NOT NULL,
    nivel_dificuldade VARCHAR(20) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ATIVO',
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    atualizado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    excluido_em DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_exercicios_codigo_oficial (codigo_oficial),
    UNIQUE KEY uk_exercicios_escopo_slug (proprietario_escopo_id, slug),
    KEY idx_exercicios_nome (nome),
    KEY idx_exercicios_categoria_status (categoria, status),
    CONSTRAINT fk_exercicios_proprietario FOREIGN KEY (proprietario_usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT chk_exercicios_proprietario_uuid CHECK (proprietario_usuario_id IS NULL OR proprietario_usuario_id <> X'00000000000000000000000000000000'),
    CONSTRAINT chk_exercicios_codigo_oficial CHECK (proprietario_usuario_id IS NULL OR codigo_oficial IS NULL),
    CONSTRAINT chk_exercicios_categoria CHECK (categoria IN ('FORCA', 'CARDIO', 'MOBILIDADE', 'ALONGAMENTO', 'FUNCIONAL', 'OUTRO')),
    CONSTRAINT chk_exercicios_dificuldade CHECK (nivel_dificuldade IS NULL OR nivel_dificuldade IN ('INICIANTE', 'INTERMEDIARIO', 'AVANCADO')),
    CONSTRAINT chk_exercicios_status CHECK (status IN ('RASCUNHO', 'ATIVO', 'INATIVO'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE variacoes_exercicios (
    id BINARY(16) NOT NULL,
    exercicio_id BINARY(16) NOT NULL,
    proprietario_usuario_id BINARY(16) NULL COMMENT 'NULL representa variação oficial; preenchido representa variação particular',
    proprietario_escopo_id BINARY(16) GENERATED ALWAYS AS (COALESCE(proprietario_usuario_id, X'00000000000000000000000000000000')) VIRTUAL,
    nome VARCHAR(160) NOT NULL,
    slug VARCHAR(180) NOT NULL,
    descricao TEXT NULL,
    instrucoes_execucao TEXT NULL,
    nivel_dificuldade VARCHAR(20) NULL,
    equipamento_principal_id BINARY(16) NOT NULL,
    met DECIMAL(4,2) NULL COMMENT 'MET de referência para estimativas; NULL quando não validado',
    status VARCHAR(20) NOT NULL DEFAULT 'ATIVO',
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    atualizado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    excluido_em DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_variacoes_exercicio_escopo_slug (exercicio_id, proprietario_escopo_id, slug),
    KEY idx_variacoes_proprietario (proprietario_usuario_id),
    KEY idx_variacoes_equipamento (equipamento_principal_id),
    CONSTRAINT fk_variacoes_exercicio FOREIGN KEY (exercicio_id) REFERENCES exercicios (id) ON DELETE RESTRICT,
    CONSTRAINT fk_variacoes_proprietario FOREIGN KEY (proprietario_usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT fk_variacoes_equipamento_principal FOREIGN KEY (equipamento_principal_id) REFERENCES equipamentos (id) ON DELETE RESTRICT,
    CONSTRAINT chk_variacoes_proprietario_uuid CHECK (proprietario_usuario_id IS NULL OR proprietario_usuario_id <> X'00000000000000000000000000000000'),
    CONSTRAINT chk_variacoes_met CHECK (met IS NULL OR (met > 0 AND met <= 30)),
    CONSTRAINT chk_variacoes_dificuldade CHECK (nivel_dificuldade IS NULL OR nivel_dificuldade IN ('INICIANTE', 'INTERMEDIARIO', 'AVANCADO')),
    CONSTRAINT chk_variacoes_status CHECK (status IN ('RASCUNHO', 'ATIVO', 'INATIVO'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE variacao_equipamentos_auxiliares (
    variacao_id BINARY(16) NOT NULL,
    equipamento_id BINARY(16) NOT NULL,
    PRIMARY KEY (variacao_id, equipamento_id),
    CONSTRAINT fk_variacao_equip_aux_variacao FOREIGN KEY (variacao_id) REFERENCES variacoes_exercicios (id) ON DELETE CASCADE,
    CONSTRAINT fk_variacao_equip_aux_equipamento FOREIGN KEY (equipamento_id) REFERENCES equipamentos (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE variacao_grupos_musculares (
    variacao_id BINARY(16) NOT NULL,
    grupo_muscular_id BINARY(16) NOT NULL,
    papel VARCHAR(20) NOT NULL,
    prioridade TINYINT UNSIGNED NOT NULL DEFAULT 1,
    nivel_ativacao TINYINT UNSIGNED NULL,
    PRIMARY KEY (variacao_id, grupo_muscular_id),
    KEY idx_variacao_musculos_grupo (grupo_muscular_id),
    CONSTRAINT fk_variacao_musculos_variacao FOREIGN KEY (variacao_id) REFERENCES variacoes_exercicios (id) ON DELETE CASCADE,
    CONSTRAINT fk_variacao_musculos_grupo FOREIGN KEY (grupo_muscular_id) REFERENCES grupos_musculares (id) ON DELETE RESTRICT,
    CONSTRAINT chk_variacao_musculos_papel CHECK (papel IN ('PRIMARIO', 'SECUNDARIO', 'ESTABILIZADOR')),
    CONSTRAINT chk_variacao_musculos_ativacao CHECK (nivel_ativacao IS NULL OR (nivel_ativacao BETWEEN 1 AND 5))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE midias_variacao (
    id BINARY(16) NOT NULL,
    variacao_id BINARY(16) NOT NULL,
    tipo VARCHAR(30) NOT NULL,
    provedor_armazenamento VARCHAR(40) NOT NULL,
    chave_arquivo VARCHAR(500) NOT NULL,
    chave_preview VARCHAR(500) NULL,
    formato VARCHAR(20) NULL,
    mime_type VARCHAR(100) NULL,
    duracao_segundos DECIMAL(8,2) NULL,
    principal BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(20) NOT NULL DEFAULT 'PROCESSANDO',
    ordem SMALLINT UNSIGNED NOT NULL DEFAULT 1,
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_midias_variacao (variacao_id, status, ordem),
    CONSTRAINT fk_midias_variacao FOREIGN KEY (variacao_id) REFERENCES variacoes_exercicios (id) ON DELETE CASCADE,
    CONSTRAINT chk_midias_tipo CHECK (tipo IN ('IMAGEM', 'VIDEO', 'ANIMACAO_RENDERIZADA', 'MODELO_3D')),
    CONSTRAINT chk_midias_status CHECK (status IN ('PROCESSANDO', 'DISPONIVEL', 'INDISPONIVEL', 'ARQUIVADA'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;