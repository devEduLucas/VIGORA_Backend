-- V3 - Fichas, dias, exercícios prescritos e histórico de sessões.
-- Os registros de sessão preservam snapshots para não depender do estado futuro do catálogo/ficha.

CREATE TABLE fichas_treino (
    id BINARY(16) NOT NULL,
    usuario_id BINARY(16) NOT NULL,
    nome VARCHAR(140) NOT NULL,
    descricao VARCHAR(600) NULL,
    ativa BOOLEAN NOT NULL DEFAULT TRUE,
    versao INT UNSIGNED NOT NULL DEFAULT 1,
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    atualizado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    excluido_em DATETIME(6) NULL,
    PRIMARY KEY (id),
    KEY idx_fichas_usuario_ativa (usuario_id, ativa),
    CONSTRAINT fk_fichas_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE dias_treino (
    id BINARY(16) NOT NULL,
    ficha_treino_id BINARY(16) NOT NULL,
    nome VARCHAR(100) NOT NULL,
    ordem SMALLINT UNSIGNED NOT NULL,
    observacoes VARCHAR(500) NULL,
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    atualizado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_dias_ficha_ordem (ficha_treino_id, ordem),
    CONSTRAINT fk_dias_ficha FOREIGN KEY (ficha_treino_id) REFERENCES fichas_treino (id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE exercicios_treino (
    id BINARY(16) NOT NULL,
    dia_treino_id BINARY(16) NOT NULL,
    variacao_exercicio_id BINARY(16) NOT NULL,
    ordem SMALLINT UNSIGNED NOT NULL,
    descanso_padrao_segundos SMALLINT UNSIGNED NULL,
    observacoes VARCHAR(500) NULL,
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    UNIQUE KEY uk_exercicios_dia_ordem (dia_treino_id, ordem),
    KEY idx_exercicios_treino_variacao (variacao_exercicio_id),
    CONSTRAINT fk_exercicios_treino_dia FOREIGN KEY (dia_treino_id) REFERENCES dias_treino (id) ON DELETE CASCADE,
    CONSTRAINT fk_exercicios_treino_variacao FOREIGN KEY (variacao_exercicio_id) REFERENCES variacoes_exercicios (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE prescricoes_series (
    id BINARY(16) NOT NULL,
    exercicio_treino_id BINARY(16) NOT NULL,
    ordem SMALLINT UNSIGNED NOT NULL,
    repeticoes_min SMALLINT UNSIGNED NULL,
    repeticoes_max SMALLINT UNSIGNED NULL,
    carga_alvo_kg DECIMAL(7,2) NULL,
    descanso_segundos SMALLINT UNSIGNED NULL,
    duracao_segundos INT UNSIGNED NULL,
    distancia_m DECIMAL(10,2) NULL,
    rpe_alvo DECIMAL(3,1) NULL,
    observacoes VARCHAR(300) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_prescricoes_exercicio_ordem (exercicio_treino_id, ordem),
    CONSTRAINT fk_prescricoes_exercicio FOREIGN KEY (exercicio_treino_id) REFERENCES exercicios_treino (id) ON DELETE CASCADE,
    CONSTRAINT chk_prescricoes_repeticoes CHECK (repeticoes_min IS NULL OR repeticoes_max IS NULL OR repeticoes_max >= repeticoes_min),
    CONSTRAINT chk_prescricoes_carga CHECK (carga_alvo_kg IS NULL OR carga_alvo_kg >= 0),
    CONSTRAINT chk_prescricoes_distancia CHECK (distancia_m IS NULL OR distancia_m >= 0),
    CONSTRAINT chk_prescricoes_rpe CHECK (rpe_alvo IS NULL OR (rpe_alvo >= 0 AND rpe_alvo <= 10))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE sessoes_treino (
    id BINARY(16) NOT NULL,
    usuario_id BINARY(16) NOT NULL,
    ficha_treino_id BINARY(16) NULL,
    dia_treino_id BINARY(16) NULL,
    nome_ficha_snapshot VARCHAR(140) NULL,
    nome_dia_snapshot VARCHAR(100) NULL,
    fuso_horario_snapshot VARCHAR(64) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'EM_ANDAMENTO',
    iniciada_em DATETIME(6) NOT NULL,
    finalizada_em DATETIME(6) NULL,
    observacoes VARCHAR(1000) NULL,
    percepcao_esforco DECIMAL(3,1) NULL,
    peso_kg_snapshot DECIMAL(6,2) NULL,
    calorias_estimadas DECIMAL(10,2) NULL,
    usuario_sessao_ativa_id BINARY(16) GENERATED ALWAYS AS (CASE WHEN status = 'EM_ANDAMENTO' THEN usuario_id ELSE NULL END) VIRTUAL,
    criado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    atualizado_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    PRIMARY KEY (id),
    KEY idx_sessoes_usuario_inicio (usuario_id, iniciada_em),
    KEY idx_sessoes_usuario_status (usuario_id, status),
    UNIQUE KEY uk_sessoes_usuario_ativa (usuario_sessao_ativa_id),
    CONSTRAINT fk_sessoes_usuario FOREIGN KEY (usuario_id) REFERENCES usuarios (id) ON DELETE CASCADE,
    CONSTRAINT fk_sessoes_ficha FOREIGN KEY (ficha_treino_id) REFERENCES fichas_treino (id) ON DELETE SET NULL,
    CONSTRAINT fk_sessoes_dia FOREIGN KEY (dia_treino_id) REFERENCES dias_treino (id) ON DELETE SET NULL,
    CONSTRAINT chk_sessoes_peso_snapshot CHECK (peso_kg_snapshot IS NULL OR (peso_kg_snapshot > 0 AND peso_kg_snapshot <= 500)),
    CONSTRAINT chk_sessoes_calorias CHECK (calorias_estimadas IS NULL OR calorias_estimadas >= 0),
    CONSTRAINT chk_sessoes_status CHECK (status IN ('EM_ANDAMENTO', 'CONCLUIDA', 'CANCELADA')),
    CONSTRAINT chk_sessoes_esforco CHECK (percepcao_esforco IS NULL OR (percepcao_esforco >= 0 AND percepcao_esforco <= 10)),
    CONSTRAINT chk_sessoes_datas CHECK (finalizada_em IS NULL OR finalizada_em >= iniciada_em)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE exercicios_sessao (
    id BINARY(16) NOT NULL,
    sessao_treino_id BINARY(16) NOT NULL,
    exercicio_treino_id BINARY(16) NULL,
    variacao_exercicio_id BINARY(16) NULL,
    ordem SMALLINT UNSIGNED NOT NULL,
    nome_exercicio_snapshot VARCHAR(160) NOT NULL,
    nome_variacao_snapshot VARCHAR(160) NOT NULL,
    equipamento_principal_snapshot VARCHAR(120) NULL,
    grupos_musculares_snapshot JSON NULL,
    instrucoes_snapshot TEXT NULL,
    met_snapshot DECIMAL(4,2) NULL,
    iniciado_em DATETIME(6) NULL,
    finalizado_em DATETIME(6) NULL,
    observacoes VARCHAR(800) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_exercicios_sessao_ordem (sessao_treino_id, ordem),
    KEY idx_exercicios_sessao_variacao (variacao_exercicio_id),
    CONSTRAINT fk_exercicios_sessao_sessao FOREIGN KEY (sessao_treino_id) REFERENCES sessoes_treino (id) ON DELETE CASCADE,
    CONSTRAINT fk_exercicios_sessao_exercicio_treino FOREIGN KEY (exercicio_treino_id) REFERENCES exercicios_treino (id) ON DELETE SET NULL,
    CONSTRAINT fk_exercicios_sessao_variacao FOREIGN KEY (variacao_exercicio_id) REFERENCES variacoes_exercicios (id) ON DELETE SET NULL,
    CONSTRAINT chk_exercicios_sessao_met CHECK (met_snapshot IS NULL OR (met_snapshot > 0 AND met_snapshot <= 30)),
    CONSTRAINT chk_exercicios_sessao_datas CHECK (finalizado_em IS NULL OR iniciado_em IS NULL OR finalizado_em >= iniciado_em)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE prescricoes_sessao (
    id BINARY(16) NOT NULL,
    exercicio_sessao_id BINARY(16) NOT NULL,
    ordem SMALLINT UNSIGNED NOT NULL,
    repeticoes_min SMALLINT UNSIGNED NULL,
    repeticoes_max SMALLINT UNSIGNED NULL,
    carga_alvo_kg DECIMAL(7,2) NULL,
    descanso_segundos SMALLINT UNSIGNED NULL,
    duracao_segundos INT UNSIGNED NULL,
    distancia_m DECIMAL(10,2) NULL,
    rpe_alvo DECIMAL(3,1) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_prescricoes_sessao_ordem (exercicio_sessao_id, ordem),
    CONSTRAINT fk_prescricoes_sessao_exercicio FOREIGN KEY (exercicio_sessao_id) REFERENCES exercicios_sessao (id) ON DELETE CASCADE,
    CONSTRAINT chk_prescricoes_sessao_reps CHECK (repeticoes_min IS NULL OR repeticoes_max IS NULL OR repeticoes_max >= repeticoes_min),
    CONSTRAINT chk_prescricoes_sessao_carga CHECK (carga_alvo_kg IS NULL OR carga_alvo_kg >= 0),
    CONSTRAINT chk_prescricoes_sessao_distancia CHECK (distancia_m IS NULL OR distancia_m >= 0),
    CONSTRAINT chk_prescricoes_sessao_rpe CHECK (rpe_alvo IS NULL OR (rpe_alvo >= 0 AND rpe_alvo <= 10))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE series_sessao (
    id BINARY(16) NOT NULL,
    exercicio_sessao_id BINARY(16) NOT NULL,
    ordem SMALLINT UNSIGNED NOT NULL,
    tipo_serie VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    repeticoes SMALLINT UNSIGNED NULL,
    carga_kg DECIMAL(7,2) NULL,
    descanso_segundos SMALLINT UNSIGNED NULL,
    duracao_segundos INT UNSIGNED NULL,
    distancia_m DECIMAL(10,2) NULL,
    rpe DECIMAL(3,1) NULL,
    rir DECIMAL(3,1) NULL,
    concluida_em DATETIME(6) NULL,
    observacoes VARCHAR(300) NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_series_sessao_ordem (exercicio_sessao_id, ordem),
    CONSTRAINT fk_series_sessao_exercicio FOREIGN KEY (exercicio_sessao_id) REFERENCES exercicios_sessao (id) ON DELETE CASCADE,
    CONSTRAINT chk_series_sessao_tipo CHECK (tipo_serie IN ('NORMAL', 'AQUECIMENTO', 'DROP_SET', 'REST_PAUSE', 'FALHA', 'OUTRA')),
    CONSTRAINT chk_series_sessao_carga CHECK (carga_kg IS NULL OR carga_kg >= 0),
    CONSTRAINT chk_series_sessao_distancia CHECK (distancia_m IS NULL OR distancia_m >= 0),
    CONSTRAINT chk_series_sessao_rpe CHECK (rpe IS NULL OR (rpe >= 0 AND rpe <= 10)),
    CONSTRAINT chk_series_sessao_rir CHECK (rir IS NULL OR (rir >= 0 AND rir <= 10))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;