-- V4 - Catálogo nutricional, porções, metas, refeições e snapshots do consumo.
-- Os valores nutricionais do item consumido são preservados mesmo que o alimento-fonte seja atualizado.

CREATE TABLE fontes_nutricionais (
    id BINARY(16) NOT NULL,
    codigo VARCHAR(50) NOT NULL,
    nome VARCHAR(120) NOT NULL,
    versao_base VARCHAR(80) NULL,
    atribuicao TEXT NULL,
    licenca_nome VARCHAR(120) NULL,
    licenca_url VARCHAR(500) NULL,
    fonte_url VARCHAR(500) NULL,
    ativa BOOLEAN NOT NULL DEFAULT TRUE,
    PRIMARY KEY (id),
    UNIQUE KEY uk_fontes_nutricionais_codigo (codigo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE nutrientes (
    id BINARY(16) NOT NULL,
    codigo VARCHAR(50) NOT NULL,
    nome VARCHAR(100) NOT NULL,
    unidade VARCHAR(20) NOT NULL,
    descricao VARCHAR(300) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_nutrientes_codigo (codigo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE alimentos (
    id BINARY(16) NOT NULL,
    proprietario_usuario_id BINARY(16) NULL COMMENT 'NULL representa item global/curado; preenchido representa alimento particular',
    fonte_nutricional_id BINARY(16) NULL,
    identificador_externo VARCHAR(120) NULL,
    nome VARCHAR(180) NOT NULL,
    marca VARCHAR(120) NULL,
    categoria VARCHAR(80) NULL,
    preparacao VARCHAR(120) NULL,
    base_medida VARCHAR(2) NOT NULL DEFAULT 'G' COMMENT 'Base dos valores por 100: G ou ML',
    densidade_g_ml DECIMAL(9,5) NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ATIVO',
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    atualizado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    excluido_em DATETIME(6) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_alimentos_fonte_externo (fonte_nutricional_id, identificador_externo),
    KEY idx_alimentos_nome (nome),
    KEY idx_alimentos_marca_nome (marca, nome),
    KEY idx_alimentos_proprietario (proprietario_usuario_id),
    CONSTRAINT fk_alimentos_proprietario FOREIGN KEY (proprietario_usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT fk_alimentos_fonte FOREIGN KEY (fonte_nutricional_id) REFERENCES fontes_nutricionais (id) ON DELETE SET NULL,
    CONSTRAINT chk_alimentos_base CHECK (base_medida IN ('G', 'ML')),
    CONSTRAINT chk_alimentos_densidade CHECK (densidade_g_ml IS NULL OR densidade_g_ml > 0),
    CONSTRAINT chk_alimentos_status CHECK (status IN ('RASCUNHO', 'ATIVO', 'INATIVO'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE alimento_nutrientes (
    alimento_id BINARY(16) NOT NULL,
    nutriente_id BINARY(16) NOT NULL,
    quantidade_por_100 DECIMAL(12,4) NOT NULL,
    PRIMARY KEY (alimento_id, nutriente_id),
    CONSTRAINT fk_alimento_nutrientes_alimento FOREIGN KEY (alimento_id) REFERENCES alimentos (id) ON DELETE CASCADE,
    CONSTRAINT fk_alimento_nutrientes_nutriente FOREIGN KEY (nutriente_id) REFERENCES nutrientes (id) ON DELETE RESTRICT,
    CONSTRAINT chk_alimento_nutrientes_quantidade CHECK (quantidade_por_100 >= 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE porcoes_alimentos (
    id BINARY(16) NOT NULL,
    alimento_id BINARY(16) NOT NULL,
    nome VARCHAR(100) NOT NULL,
    quantidade_referencia DECIMAL(10,3) NOT NULL DEFAULT 1,
    unidade_referencia VARCHAR(30) NOT NULL,
    equivalente_gramas DECIMAL(10,3) NULL,
    equivalente_ml DECIMAL(10,3) NULL,
    padrao BOOLEAN NOT NULL DEFAULT FALSE,
    PRIMARY KEY (id),
    UNIQUE KEY uk_porcoes_alimento_nome (alimento_id, nome),
    CONSTRAINT fk_porcoes_alimento FOREIGN KEY (alimento_id) REFERENCES alimentos (id) ON DELETE CASCADE,
    CONSTRAINT chk_porcoes_quantidade CHECK (quantidade_referencia > 0),
    CONSTRAINT chk_porcoes_equivalencia CHECK ((equivalente_gramas IS NOT NULL AND equivalente_gramas > 0) OR (equivalente_ml IS NOT NULL AND equivalente_ml > 0))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE metas_nutricionais (
    id BINARY(16) NOT NULL,
    usuario_id BINARY(16) NOT NULL,
    objetivo_usuario_id BINARY(16) NULL,
    calorias_kcal DECIMAL(9,2) NULL,
    proteinas_g DECIMAL(8,2) NULL,
    carboidratos_g DECIMAL(8,2) NULL,
    gorduras_g DECIMAL(8,2) NULL,
    fibras_g DECIMAL(8,2) NULL,
    origem VARCHAR(30) NOT NULL DEFAULT 'USUARIO',
    vigencia_inicio DATE NOT NULL,
    vigencia_fim DATE NULL,
    observacoes VARCHAR(500) NULL,
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_metas_nutricionais_usuario_vigencia (usuario_id, vigencia_inicio, vigencia_fim),
    CONSTRAINT fk_metas_nutricionais_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT fk_metas_nutricionais_objetivo FOREIGN KEY (objetivo_usuario_id) REFERENCES objetivos_usuario (id) ON DELETE SET NULL,
    CONSTRAINT chk_metas_nutricionais_origem CHECK (origem IN ('USUARIO', 'PROFISSIONAL', 'CALCULO_SISTEMA')),
    CONSTRAINT chk_metas_nutricionais_valores CHECK (
        (calorias_kcal IS NULL OR calorias_kcal >= 0) AND
        (proteinas_g IS NULL OR proteinas_g >= 0) AND
        (carboidratos_g IS NULL OR carboidratos_g >= 0) AND
        (gorduras_g IS NULL OR gorduras_g >= 0) AND
        (fibras_g IS NULL OR fibras_g >= 0)
    ),
    CONSTRAINT chk_metas_nutricionais_vigencia CHECK (vigencia_fim IS NULL OR vigencia_fim >= vigencia_inicio)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE refeicoes (
    id BINARY(16) NOT NULL,
    usuario_id BINARY(16) NOT NULL,
    nome VARCHAR(100) NOT NULL,
    tipo VARCHAR(30) NOT NULL,
    consumida_em DATETIME(6) NOT NULL,
    fuso_horario_snapshot VARCHAR(64) NOT NULL,
    observacoes VARCHAR(600) NULL,
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    atualizado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    excluido_em DATETIME(6) NULL,
    PRIMARY KEY (id),
    KEY idx_refeicoes_usuario_data (usuario_id, consumida_em),
    KEY idx_refeicoes_usuario_tipo_data (usuario_id, tipo, consumida_em),
    CONSTRAINT fk_refeicoes_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT chk_refeicoes_tipo CHECK (tipo IN ('CAFE_MANHA', 'LANCHE_MANHA', 'ALMOCO', 'LANCHE_TARDE', 'JANTAR', 'CEIA', 'OUTRA'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE itens_refeicao (
    id BINARY(16) NOT NULL,
    refeicao_id BINARY(16) NOT NULL,
    alimento_id BINARY(16) NULL,
    nome_alimento_snapshot VARCHAR(180) NOT NULL,
    marca_snapshot VARCHAR(120) NULL,
    quantidade_informada DECIMAL(10,3) NOT NULL,
    unidade_informada VARCHAR(30) NOT NULL,
    gramas_consumidas DECIMAL(10,3) NULL,
    mililitros_consumidos DECIMAL(10,3) NULL,
    calorias_kcal_snapshot DECIMAL(10,3) NOT NULL,
    proteinas_g_snapshot DECIMAL(10,3) NOT NULL,
    carboidratos_g_snapshot DECIMAL(10,3) NOT NULL,
    gorduras_g_snapshot DECIMAL(10,3) NOT NULL,
    fibras_g_snapshot DECIMAL(10,3) NOT NULL,
    sodio_mg_snapshot DECIMAL(10,3) NULL,
    outros_nutrientes_snapshot JSON NULL COMMENT 'Micronutrientes e nutrientes adicionais preservados no consumo',
    fonte_nome_snapshot VARCHAR(120) NULL,
    fonte_versao_snapshot VARCHAR(80) NULL,
    referencia_nutricional_snapshot VARCHAR(300) NULL,
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_itens_refeicao_refeicao (refeicao_id),
    KEY idx_itens_refeicao_alimento (alimento_id),
    CONSTRAINT fk_itens_refeicao_refeicao FOREIGN KEY (refeicao_id) REFERENCES refeicoes (id) ON DELETE CASCADE,
    CONSTRAINT fk_itens_refeicao_alimento FOREIGN KEY (alimento_id) REFERENCES alimentos (id) ON DELETE SET NULL,
    CONSTRAINT chk_itens_refeicao_quantidade CHECK (quantidade_informada > 0),
    CONSTRAINT chk_itens_refeicao_calorias CHECK (calorias_kcal_snapshot >= 0),
    CONSTRAINT chk_itens_refeicao_proteinas CHECK (proteinas_g_snapshot >= 0),
    CONSTRAINT chk_itens_refeicao_carboidratos CHECK (carboidratos_g_snapshot >= 0),
    CONSTRAINT chk_itens_refeicao_gorduras CHECK (gorduras_g_snapshot >= 0),
    CONSTRAINT chk_itens_refeicao_fibras CHECK (fibras_g_snapshot >= 0),
    CONSTRAINT chk_itens_refeicao_gramas CHECK (gramas_consumidas IS NULL OR gramas_consumidas > 0),
    CONSTRAINT chk_itens_refeicao_ml CHECK (mililitros_consumidos IS NULL OR mililitros_consumidos > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;