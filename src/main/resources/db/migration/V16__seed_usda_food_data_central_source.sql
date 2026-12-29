-- V16 - External source metadata for USDA FoodData Central fallback foods.
INSERT INTO fontes_nutricionais (
    id, codigo, nome, versao_base, atribuicao,
    licenca_nome, licenca_url, fonte_url, ativa
) VALUES (
    UUID_TO_BIN('20000000-0000-4000-8000-000000000002'),
    'USDA_FDC',
    'USDA FoodData Central',
    'FoodData Central API',
    'U.S. Department of Agriculture, Agricultural Research Service. FoodData Central. https://fdc.nal.usda.gov/',
    'CC0 1.0 Universal',
    'https://creativecommons.org/publicdomain/zero/1.0/',
    'https://fdc.nal.usda.gov/api-guide/',
    TRUE
);
