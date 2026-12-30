-- V19 - Guarantee that an account can have at most one active, non-deleted workout.
-- Keep the most recently updated active workout and deactivate older duplicates before adding the unique key.
WITH ranked_active_workouts AS (
    SELECT
        id,
        ROW_NUMBER() OVER (
            PARTITION BY usuario_id
            ORDER BY atualizado_em DESC, criado_em DESC, id DESC
        ) AS active_rank
    FROM fichas_treino
    WHERE ativa = TRUE
      AND excluido_em IS NULL
)
UPDATE fichas_treino workout
JOIN ranked_active_workouts ranked ON ranked.id = workout.id
SET workout.ativa = FALSE
WHERE ranked.active_rank > 1;

-- TiDB validates all objects in a multi-clause ALTER TABLE against the original
-- schema, so the generated column and its index must be created separately.
ALTER TABLE fichas_treino
    ADD COLUMN usuario_ficha_ativa_id BINARY(16)
        GENERATED ALWAYS AS (
            CASE
                WHEN ativa = TRUE AND excluido_em IS NULL THEN usuario_id
                ELSE NULL
            END
        ) VIRTUAL;

CREATE UNIQUE INDEX uk_fichas_usuario_ativa
    ON fichas_treino (usuario_ficha_ativa_id);
