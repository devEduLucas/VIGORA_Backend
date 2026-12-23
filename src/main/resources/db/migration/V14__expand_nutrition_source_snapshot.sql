-- V14 - Preserve complete nutrition source attribution in immutable meal-item snapshots.
ALTER TABLE itens_refeicao
    MODIFY referencia_nutricional_snapshot TEXT NULL;
