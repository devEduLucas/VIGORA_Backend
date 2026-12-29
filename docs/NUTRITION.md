# Módulo de nutrição

## Escopo implementado

O módulo oferece catálogo global e particular de alimentos, nutrientes por 100 g/100 ml, porções, conversões explícitas, refeições com snapshots, metas por vigência e resumo diário no fuso configurado pelo usuário.

## Catálogo de alimentos

| Método | Rota | Permissão |
|---|---|---|
| GET | `/api/v1/nutrition/foods?q=arroz&page=0&size=20` | `NUTRITION_READ` |
| GET | `/api/v1/nutrition/foods/{id}` | `NUTRITION_READ` |
| POST | `/api/v1/nutrition/foods` | `NUTRITION_WRITE` |
| PUT | `/api/v1/nutrition/foods/{id}` | `NUTRITION_WRITE` |
| DELETE | `/api/v1/nutrition/foods/{id}` | `NUTRITION_WRITE` |

A busca é paginada e retorna alimentos oficiais ou pertencentes ao usuário. Alimentos globais são somente leitura para usuários comuns; o POST cria alimento particular. O cadastro aceita a lista de nutrientes que existe para o alimento, sem exigir que todos tenham sido medidos. Valor ausente não é tratado como zero. O PUT substitui todos os campos editáveis, nutrientes e porções de um alimento particular pertencente ao usuário autenticado. O DELETE faz exclusão lógica e retira o alimento das consultas atuais. Itens de refeição não são recalculados nem removidos: continuam com nome, marca, valores e origem registrados no snapshot histórico.

## Catálogo oficial TACO

A migration V14 amplia o campo de atribuição guardado em cada item da refeição para preservar a referência completa da fonte. As migrations V12/V13 importam **597 alimentos** e **19.694 valores de nutrientes** da Tabela Brasileira de Composição de Alimentos (TACO), 4ª edição revista/ampliada, NEPA/UNICAMP (2011). A fonte inclui a tabela de composição e o subconjunto de ácidos graxos disponível para 423 alimentos. A fonte de origem, versão e atribuição acompanham os itens.

Referência bibliográfica a manter na interface e documentação:
NEPA/UNICAMP. *Tabela Brasileira de Composição de Alimentos (TACO)*. 4. ed. rev. e ampl. Campinas: NEPA-UNICAMP, 2011. Fonte primária e publicações: https://nepa.unicamp.br/publicacoes/.

O CSV normalizado utilizado na geração das migrations está referenciado em `fonte_nutricional`/documentação (versão 1.12.0, commit `6cd41d15204e5b4b6dab410c38565b93fed9361f`). A normalização não substitui a publicação primária, que é a referência bibliográfica.

Todos os registros TACO possuem porção padrão exata de 100 g. Não foram inventadas equivalências de xícara, colher ou unidade doméstica. Para porções em ml, é necessária equivalência cadastrada ou densidade conhecida.

## Representação de valores ausentes e anomalias

- Célula vazia na fonte não é gravada em `alimento_nutrientes`; aparece em `missingNutrients` na resposta.
- No cálculo da refeição, nutrientes ausentes permanecem `null`, não zero. O snapshot armazena a lista `nutrientes_ausentes_snapshot`.
- Valor zero medido é preservado como zero.
- Valores de traço representados por `1e-5` são armazenados com seis casas decimais.
- Quatro valores negativos de carboidrato que aparecem na base publicada permanecem preservados na composição original por rastreabilidade. No cálculo de consumo, carboidrato negativo é sinalizado como indisponível para evitar um total fisicamente inválido.
- A fonte tem campos opcionais; não se deve interpretar ausência de ácidos graxos, colesterol, fibra ou minerais como zero.

## Conversões e cálculo

- Alimento com base `G` é calculado em gramas.
- Alimento com base `ML` é calculado em mililitros.
- Massa-volume só é convertida quando existe densidade específica validada para o alimento.
- Porção cadastrada aplica a equivalência dessa própria porção.
- Não há conversão universal assumida entre xícara/colher/unidade e massa.
- Quantidade consumida deve ser positiva.

Macros e energia são multiplicados pela quantidade equivalente na unidade-base e arredondados para três casas decimais. Campos sem dado continuam nulos. A resposta de refeição/resumo indica quantos itens têm nutrientes incompletos; um total parcial não deve ser confundido com total completo.

## Refeições

| Método | Rota | Permissão |
|---|---|---|
| GET | `/api/v1/nutrition/meals?page=0&size=20&from=&to=` | `NUTRITION_READ` |
| GET | `/api/v1/nutrition/meals/{id}` | `NUTRITION_READ` |
| POST | `/api/v1/nutrition/meals` | `NUTRITION_WRITE` |
| PUT | `/api/v1/nutrition/meals/{id}` | `NUTRITION_WRITE` |
| DELETE | `/api/v1/nutrition/meals/{id}` | `NUTRITION_WRITE` |

Cada item preserva nome/marca, quantidade, unidade, gramas/ml quando conhecidos, energia, macros, sódio, outros nutrientes, nutrientes ausentes e referência da fonte. Alterações futuras no catálogo não alteram o histórico alimentar. O PUT de refeição é uma substituição completa: recalcula e substitui os snapshots dos itens de forma atômica, mantendo o fuso horário original da gravação. A exclusão da refeição é lógica.

## Metas e resumo diário

| Método | Rota | Permissão |
|---|---|---|
| POST | `/api/v1/nutrition/goals` | `NUTRITION_WRITE` |
| PUT | `/api/v1/nutrition/goals/{id}` | `NUTRITION_WRITE` |
| PATCH | `/api/v1/nutrition/goals/{id}/end` | `NUTRITION_WRITE` |
| GET | `/api/v1/nutrition/goals/current?date=2026-12-23` | `NUTRITION_READ` |
| GET | `/api/v1/nutrition/summary/daily?date=2026-12-23` | `NUTRITION_READ` |

Metas aceitam kcal, proteínas, carboidratos, gorduras e fibras, com início/fim de vigência. POST e PUT verificam sobreposição de períodos sob lock transacional por usuário. O PATCH de encerramento define a data final, exige que ela não anteceda o início e também verifica conflitos. O resumo diário usa o fuso do perfil para calcular o intervalo civil local e então agrega por instantes.

## Assistente de nutrição com IA

A primeira versão do assistente está documentada em [NUTRITION_AI.md](NUTRITION_AI.md). Ela interpreta descrições com Gemini, busca primeiro no catálogo TACO, usa USDA FoodData Central como complemento e exige revisão/confirmacão antes de salvar. As chaves dos provedores são configuradas somente no ambiente do backend.

## Limitações conhecidas

Ainda não há importador administrativo em runtime, inclusão de porções personalizadas em alimento global, histórico paginado de metas, relatório avançado de micronutrientes ou barcode/Open Food Facts.
