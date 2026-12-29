# Nutrição com IA — primeira versão

## Fluxo

O backend expõe duas operações autenticadas para a funcionalidade de adicionar uma refeição com IA:

1. POST /api/v1/nutrition/ai/analyze recebe uma descrição em linguagem natural.
2. POST /api/v1/nutrition/ai/meals registra a refeição depois de o usuário revisar os alimentos, selecionar a fonte e confirmar as quantidades.

As duas rotas exigem a autoridade NUTRITION_WRITE.

A análise **não grava uma refeição nem um alimento**. Ela:
- usa Gemini para extrair nomes, preparação e quantidade descrita;
- procura primeiro correspondências no catálogo TACO/local;
- consulta USDA FoodData Central somente quando não encontra uma correspondência local;
- devolve opções, macros por 100 g, origem e nutrientes ausentes;
- sinaliza quantidades estimadas ou não informadas para confirmação explícita.

A rota de confirmação recebe somente referências de alimento e quantidade em gramas. O backend consulta novamente os dados da fonte, resolve o alimento no catálogo e utiliza o fluxo existente NutritionService.createMeal e NutritionCalculator. Valores nutricionais enviados pelo aplicativo não são aceitos como fonte de verdade.

## Configuração

Defina no ambiente do backend:

- GEMINI_API_KEY: chave do Gemini Developer API.
- GEMINI_MODEL: opcional; padrão gemini-3.8-flash.
- USDA_FDC_API_KEY: chave da API FoodData Central.

As chaves Gemini e USDA devem ficar somente no ambiente do backend (por exemplo, secrets do Render), nunca no aplicativo mobile ou no repositório.

O catálogo TACO continua funcionando sem as chaves. Sem Gemini configurado, a análise por IA retorna indisponibilidade. Sem USDA configurado, alimentos não encontrados no catálogo local são retornados sem opção externa.

## Exemplo: analisar

Requisição HTTP:

    POST /api/v1/nutrition/ai/analyze
    Authorization: Bearer <access-token>
    Content-Type: application/json

Corpo:

    {
      "description": "1 pão francês com 2 ovos mexidos e uma banana"
    }

A resposta contém o nome sugerido da refeição, os alimentos identificados, quantidades sugeridas, sinalizadores de estimativa e opções do catálogo. Os macros de cada opção são valores por 100 g; o mobile deve exibir o valor escalado usando a quantidade confirmada, e deve destacar quantidades estimadas.

## Exemplo: confirmar

Requisição HTTP:

    POST /api/v1/nutrition/ai/meals
    Authorization: Bearer <access-token>
    Content-Type: application/json

Corpo:

    {
      "name": "Café da manhã",
      "type": "CAFE_MANHA",
      "consumedAt": "2026-12-28T10:30:00Z",
      "notes": "Adicionado com assistência de IA",
      "items": [
        {
          "source": "CATALOGO",
          "foodId": "UUID-DO-ALIMENTO-TACO",
          "quantityGrams": 50
        },
        {
          "source": "USDA_FDC",
          "externalId": 123456,
          "quantityGrams": 100
        }
      ]
    }

Para itens do catálogo, envie source=CATALOGO e foodId. Para itens externos, envie source=USDA_FDC e externalId. Não envie ambos. A quantidade confirmada deve ser positiva e em gramas.

Os alimentos USDA confirmados são armazenados no catálogo compartilhado com a atribuição da fonte USDA FoodData Central. Os itens da refeição preservam snapshots nutricionais como os demais registros.

## Fontes e precisão

O TACO é a primeira fonte para alimentos brasileiros e mantém sua atribuição atual. USDA FoodData Central é uma fonte complementar; seus dados são disponibilizados sob CC0 1.0 Universal. A IA identifica alimentos e interpreta texto, mas não inventa composição nutricional.

A estimativa de gramas feita a partir de expressões como “uma unidade” é apresentada como estimativa e precisa ser revisada pelo usuário antes do registro. Se a quantidade não foi informada, o usuário deve preenchê-la. Valores nutricionais ausentes permanecem ausentes; não são convertidos para zero.
