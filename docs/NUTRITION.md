# Módulo de nutrição

## Escopo implementado

O módulo implementa catálogo global/particular de alimentos, composição nutricional por 100 g ou 100 ml, porções, conversões permitidas, registro de refeições com snapshots, metas por vigência e resumo diário no fuso do usuário.

### Alimentos

| Método | Rota | Permissão |
|---|---|---|
| GET | `/api/v1/nutrition/foods?q=arroz&page=0&size=20` | `NUTRITION_READ` |
| GET | `/api/v1/nutrition/foods/{id}` | `NUTRITION_READ` |
| POST | `/api/v1/nutrition/foods` | `NUTRITION_WRITE` |

O endpoint POST cadastra alimentos particulares do usuário. Cada alimento declara base `G` ou `ML`, valores de energia/proteínas/carboidratos/gorduras totais/fibras por 100 unidades, nutrientes opcionais como sódio e porções com equivalência em gramas e/ou mililitros. O serviço valida códigos de nutrientes, valores e porções. Dados de fontes globais são somente leitura para usuários comuns.

### Cálculo e conversões

- Em alimentos com base `G`, o cálculo é feito em gramas.
- Em alimentos com base `ML`, o cálculo é feito em mililitros.
- Massa para volume ou volume para massa só é convertido quando o alimento tem densidade `g/ml) validada.
- Porções cadastradas usam sua própria quantidade de referência e equivalência. Não há conversão genérica presumida entre unidades domésticas.
- A quantidade consumida deve ser maior que zero.
- Valores nutricionais são escalados linearmente pela quantidade equivalente na unidade-base.

O backend não infere densidade de água para alimentos sólidos, não transforma 1 xícara em um peso padrão universal e não inventa micronutrientes ausentes.

### Refeições

| Método | Rota | Permissão |
|---|---|---|
| GET | `/api/v1/nutrition/meals?page=0&size=20&from=&to=` | `NUTRITION_READ` |
| GET | `/api/v1/nutrition/meals/{id}` | `NUTRITION_READ` |
| POST | `/api/v1/nutrition/meals` | `NUTRITION_WRITE` |
| DELETE | `/api/v1/nutrition/meals/{id}` | `NUTRITION_WRITE` |

O item da refeição preserva nome, marca, quantidade, unidade, gramas/ml quando conhecidos, energia, proteínas, carboidratos, gorduras, fibras, sódio, outros nutrientes e a referência nutricional utilizada. Atualizar o catálogo posteriormente não altera o snapshot consumido. A exclusão da refeição é lógica.

### Metas e resumo diário

| Método | Rota | Permissão |
|---|---|---|
| POST | `/api/v1/nutrition/goals` | `NUTRITION_WRITE` |
| GET | `/api/v1/nutrition/goals/current?date=2026-12-23` | `NUTRITION_READ` |
| GET | `/api/v1/nutrition/summary/daily?date=2026-12-23` | `NUTRITION_READ` |

As metas incluem kcal, proteínas, carboidratos, gorduras e fibras, com início/fim de vigência. O banco é protegido por bloqueio da linha do usuário durante a verificação de sobreposição, evitando corridas entre criação simultânea. A data diária padrão é calculada no fuso cadastrado no perfil e o intervalo é convertido para instantes UTC.

## TACO / catálogo oficial

A migration V5 registra a fonte TACO e os códigos de nutrientes, mas **não contém os 597 alimentos nem os respectivos valores**. Portanto, até que os dados originais sejam importados e revisados, a pesquisa só retorna alimentos particulares criados pelos usuários; não apresente este catálogo como preenchido.

O NEPA/UNICAMP informa que a base TACO, 4ª edição revisada/ampliada, é de acesso público e pode ser usada em aplicativos com atribuição de autoria e referência bibliográfica; a publicação não deve ser apresentada como criação do app. Referência a exibir junto dos alimentos importados:

NEPA/UNICAMP. *Tabela Brasileira de Composição de Alimentos (TACO)*. 4. ed. rev. e ampl. Campinas: NEPA-UNICAMP, 2011.

Fonte e orientações: https://nepa.unicamp.br/publicacoes/

## Limites conhecidos

Não há ainda importador administrativo/bulk para CSV/XLS, nem a base oficial populada. Também não estão implementados edição de alimentos particulares, edição de refeições, fechamento/edição de metas, micronutriente completo e comparação de metas ao longo do tempo. As sugestões automáticas de dieta/IA permanecem fora do MVP.
