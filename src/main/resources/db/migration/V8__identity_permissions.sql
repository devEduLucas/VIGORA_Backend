-- V8 - Catálogo de permissões e associação das permissões aos papéis.
-- As migrations V1-V7 permanecem imutáveis após a aprovação do baseline.

CREATE TABLE permissoes (
    id BINARY(16) NOT NULL,
    codigo VARCHAR(80) NOT NULL,
    descricao VARCHAR(180) NOT NULL,
    PRIMARY KEY (id),
    UNIQUE KEY uk_permissoes_codigo (codigo)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

CREATE TABLE papel_permissoes (
    papel_id BINARY(16) NOT NULL,
    permissao_id BINARY(16) NOT NULL,
    atribuido_em DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (papel_id, permissao_id),
    CONSTRAINT fk_papel_permissoes_papel
        FOREIGN KEY (papel_id) REFERENCES papeis (id) ON DELETE CASCADE,
    CONSTRAINT fk_papel_permissoes_permissao
        FOREIGN KEY (permissao_id) REFERENCES permissoes (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci;

INSERT INTO permissoes (id, codigo, descricao) VALUES
    (UUID_TO_BIN('11000000-0000-4000-8000-000000000001'), 'USER_READ_SELF', 'Consultar os próprios dados de usuário'),
    (UUID_TO_BIN('11000000-0000-4000-8000-000000000002'), 'USER_UPDATE_SELF', 'Atualizar os próprios dados de usuário'),
    (UUID_TO_BIN('11000000-0000-4000-8000-000000000003'), 'PROFILE_READ_SELF', 'Consultar o próprio perfil'),
    (UUID_TO_BIN('11000000-0000-4000-8000-000000000004'), 'PROFILE_UPDATE_SELF', 'Atualizar o próprio perfil'),
    (UUID_TO_BIN('11000000-0000-4000-8000-000000000005'), 'EXERCISE_READ', 'Consultar o catálogo de exercícios'),
    (UUID_TO_BIN('11000000-0000-4000-8000-000000000006'), 'EXERCISE_MANAGE', 'Gerenciar o catálogo de exercícios'),
    (UUID_TO_BIN('11000000-0000-4000-8000-000000000007'), 'WORKOUT_READ', 'Consultar fichas e sessões de treino'),
    (UUID_TO_BIN('11000000-0000-4000-8000-000000000008'), 'WORKOUT_WRITE', 'Criar e atualizar fichas e sessões de treino'),
    (UUID_TO_BIN('11000000-0000-4000-8000-000000000009'), 'NUTRITION_READ', 'Consultar dados nutricionais e refeições'),
    (UUID_TO_BIN('11000000-0000-4000-8000-000000000010'), 'NUTRITION_WRITE', 'Criar e atualizar refeições e metas nutricionais'),
    (UUID_TO_BIN('11000000-0000-4000-8000-000000000011'), 'USER_MANAGE', 'Gerenciar contas de usuários'),
    (UUID_TO_BIN('11000000-0000-4000-8000-000000000012'), 'ROLE_MANAGE', 'Gerenciar papéis e permissões');

INSERT INTO papel_permissoes (papel_id, permissao_id)
SELECT papel.id, permissao.id
FROM papeis papel
JOIN permissoes permissao
WHERE papel.codigo = 'USER'
  AND permissao.codigo IN (
      'USER_READ_SELF',
      'USER_UPDATE_SELF',
      'PROFILE_READ_SELF',
      'PROFILE_UPDATE_SELF',
      'EXERCISE_READ',
      'WORKOUT_READ',
      'WORKOUT_WRITE',
      'NUTRITION_READ',
      'NUTRITION_WRITE'
  );

INSERT INTO papel_permissoes (papel_id, permissao_id)
SELECT papel.id, permissao.id
FROM papeis papel
CROSS JOIN permissoes permissao
WHERE papel.codigo = 'ADMIN';
