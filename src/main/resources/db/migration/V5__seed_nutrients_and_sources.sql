-- V5 - Nutrientes básicos usados pelos cálculos nutricionais do MVP.
-- Os IDs são determinísticos para facilitar referências entre ambientes.

INSERT INTO nutrientes (id, codigo, nome, unidade, descricao) VALUES
(UUID_TO_BIN('00000000-0000-4000-8000-000000000001'), 'ENERGY_KCAL', 'Energia', 'kcal', 'Valor energético por 100 g ou 100 ml, conforme base do alimento.'),
(UUID_TO_BIN('00000000-0000-4000-8000-000000000002'), 'PROTEIN_G', 'Proteínas', 'g', 'Quantidade de proteínas.'),
(UUID_TO_BIN('00000000-0000-4000-8000-000000000003'), 'CARBOHYDRATE_G', 'Carboidratos', 'g', 'Quantidade de carboidratos.'),
(UUID_TO_BIN('00000000-0000-4000-8000-000000000004'), 'TOTAL_FAT_G', 'Gorduras totais', 'g', 'Quantidade de gorduras totais.'),
(UUID_TO_BIN('00000000-0000-4000-8000-000000000005'), 'FIBER_G', 'Fibras', 'g', 'Quantidade de fibras alimentares.'),
(UUID_TO_BIN('00000000-0000-4000-8000-000000000006'), 'SODIUM_MG', 'Sódio', 'mg', 'Quantidade de sódio.'),
(UUID_TO_BIN('00000000-0000-4000-8000-000000000007'), 'SATURATED_FAT_G', 'Gorduras saturadas', 'g', 'Quantidade de gorduras saturadas.'),
(UUID_TO_BIN('00000000-0000-4000-8000-000000000008'), 'SUGARS_G', 'Açúcares totais', 'g', 'Quantidade de açúcares totais.'),
(UUID_TO_BIN('00000000-0000-4000-8000-000000000009'), 'CHOLESTEROL_MG', 'Colesterol', 'mg', 'Quantidade de colesterol.');

INSERT INTO fontes_nutricionais (
    id, codigo, nome, versao_base, atribuicao,
    licenca_nome, licenca_url, fonte_url, ativa
) VALUES (
    UUID_TO_BIN('20000000-0000-4000-8000-000000000001'),
    'TACO',
    'Tabela Brasileira de Composição de Alimentos',
    '4a edição',
    'NEPA/UNICAMP — Tabela Brasileira de Composição de Alimentos (TACO), 4a edição.',
    'Consultar termos oficiais de uso e atribuição',
    'https://www.nepa.unicamp.br/taco/',
    'https://www.nepa.unicamp.br/taco/',
    TRUE
);