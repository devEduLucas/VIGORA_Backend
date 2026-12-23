# VIGORA — Visão do produto

## 1. Resumo

A VIGORA é uma plataforma de treinamento físico e acompanhamento nutricional. Seu primeiro cliente será um aplicativo Android desenvolvido separadamente com React Native, Expo e TypeScript. Este repositório contém a API e a lógica de negócio central.

A proposta não é apenas registrar exercícios. O produto deverá ajudar pessoas iniciantes e experientes a organizar seus treinos, compreender os movimentos, registrar resultados e acompanhar a alimentação em um único ambiente.

O desenvolvimento começa pelo backend: modelagem relacional, persistência, regras de negócio, segurança, endpoints e testes. As telas mobile serão construídas depois, integradas módulo a módulo à API validada.

## 2. Objetivos

- Criar e organizar fichas de treino personalizadas.
- Disponibilizar um catálogo administrado de exercícios e variações.
- Associar demonstrações visuais específicas às variações disponíveis.
- Identificar músculos primários, secundários e estabilizadores de cada movimento.
- Registrar séries, repetições, cargas, descanso, duração e distância.
- Acompanhar sessões e evolução ao longo do tempo.
- Registrar refeições e quantidades de alimentos.
- Calcular calorias e nutrientes a partir de uma fonte estruturada.
- Definir e acompanhar objetivos nutricionais.
- Facilitar registros futuros por meio de IA, sem delegar à IA a autoria dos valores nutricionais.
- Permitir uso durante o treino mesmo com conexão instável, sincronizando posteriormente.

## 3. Público-alvo

- **Iniciantes:** precisam de orientação sobre divisões de treino, exercícios e execução dos movimentos.
- **Intermediários:** querem organizar fichas, registrar cargas e acompanhar consistência.
- **Avançados:** precisam de maior personalização e histórico detalhado.

O aplicativo terá caráter informativo e de organização pessoal. Não deverá substituir avaliação de profissionais de educação física, nutricionistas ou acompanhamento médico.

## 4. Módulo de treinamento

### 4.1 Fichas e divisões

O usuário poderá criar fichas próprias, definir dias de treino e organizar exercícios. Divisões comuns poderão ser disponibilizadas como modelos educativos:

- Full Body;
- Upper/Lower;
- Push/Pull/Legs;
- ABC, ABCD e ABCDE;
- rotinas personalizadas.

Exemplo ilustrativo de Push/Pull/Legs:

| Dia | Divisão | Foco |
|---|---|---|
| Segunda | Push | Peitoral, ombros e tríceps |
| Terça | Pull | Costas e bíceps |
| Quarta | Legs | Membros inferiores |
| Quinta | Push | Peitoral, ombros e tríceps |
| Sexta | Pull | Costas e bíceps |
| Sábado | Legs | Membros inferiores |
| Domingo | Descanso | Recuperação |

O exemplo não representa uma prescrição universal. A ficha será configurável pelo usuário.

Cada exercício adicionado a um dia terá uma prescrição planejada, que poderá conter séries, faixa de repetições, carga-alvo e descanso. A prescrição deverá suportar séries diferentes dentro do mesmo exercício.

### 4.2 Catálogo oficial, exercícios e variações

O catálogo não dependerá de texto livre digitado pelo usuário. Exercícios oficiais serão cadastrados e administrados pelo sistema.

O domínio distinguirá:

- **Exercício:** movimento ou família, por exemplo, Supino reto.
- **Variação:** forma específica de execução, por exemplo, Supino reto com barra, com halteres, na máquina ou no Smith.
- **Equipamento:** equipamento principal e eventuais equipamentos auxiliares usados pela variação.
- **Grupos musculares:** músculos primários, secundários e estabilizadores.
- **Mídia:** demonstração, vídeo, imagem ou modelo 3D associado à variação.

Outros exemplos:

- Agachamento livre, goblet, no Smith e no Hack.
- Puxada alta na polia ou em máquina, com diferentes pegadas.
- Remada curvada, unilateral, baixa na polia ou articulada.
- Desenvolvimento com halteres, barra, máquina ou Smith.

O catálogo inicial deverá priorizar aproximadamente 30 a 50 variações relevantes. Não existe a necessidade de cadastrar literalmente todas as variações possíveis antes do lançamento.

### 4.3 Exercícios e variações particulares

O usuário poderá criar exercícios particulares que não existam no catálogo oficial. Esses registros serão privados e não aparecerão no catálogo global.

Também poderá criar uma variação particular de um exercício oficial, por exemplo, uma pegada ou configuração pessoal do supino. A propriedade da variação deverá ser independente da propriedade do exercício pai.

Um exercício ou variação particular não receberá uma demonstração oficial automaticamente. A aplicação deverá informar claramente quando não houver mídia validada.

### 4.4 Demonstração visual e anatomia 3D

O objetivo futuro é apresentar um modelo humano anatômico executando cada variação e destacar os músculos envolvidos.

Cada variação poderá ter:

- vídeo curto renderizado;
- modelo 3D em formato adequado;
- animação de execução;
- imagens de referência;
- instruções e erros comuns.

Uma animação de supino na máquina não deve ser reutilizada como se fosse uma demonstração de supino com barra livre.

No MVP, vídeos curtos previamente renderizados são uma alternativa mais previsível. A renderização 3D em tempo real dependerá de uma prova de conceito em dispositivo Android e de avaliação de desempenho, tamanho dos assets e compatibilidade com um development build do Expo.

O banco guarda metadados e referências de mídia; os arquivos pesados ficam em armazenamento próprio para objetos.

### 4.5 Sessões e histórico

O usuário poderá iniciar e finalizar uma sessão, registrar os exercícios executados e informar séries realizadas, repetições, carga, duração e distância quando aplicáveis.

O histórico deverá preservar snapshots dos dados relevantes no momento da sessão. Editar ou excluir uma ficha posteriormente não pode modificar um treino já realizado.

Cardio deve ser suportado, incluindo duração em segundos e distância em metros quando aplicável.

### 4.6 Treino offline

O aplicativo deverá permitir registrar uma sessão localmente quando não houver conexão. Os registros terão UUIDs gerados no dispositivo e serão sincronizados com a API posteriormente.

A sincronização precisará ser idempotente: reenvios do mesmo registro não poderão criar sessões, exercícios ou séries duplicadas. Conflitos terão regras explícitas; o horário do dispositivo não será tratado como única fonte confiável do tempo do servidor.

### 4.7 Calorias de treinamento

Como estimativa, poderá ser utilizada a fórmula baseada em MET:

**kcal = MET × 3,5 × peso_kg ÷ 200 × minutos**

A variação do exercício poderá oferecer um MET de referência. A sessão deverá preservar o peso utilizado no cálculo e armazenar as calorias estimadas para que mudanças futuras de cadastro não alterem o histórico.

O resultado deverá ser exibido como estimativa, não como medição exata do gasto energético individual.

## 5. Módulo de nutrição

### 5.1 Registro manual no MVP

O módulo de nutrição deve funcionar sem IA. O usuário poderá pesquisar um alimento, selecionar uma porção ou informar quantidade e adicioná-lo a uma refeição.

As refeições poderão representar café da manhã, almoço, lanche, jantar, ceia ou categorias personalizadas.

Cada item consumido deverá preservar a quantidade e os valores nutricionais usados naquele momento: energia, proteínas, carboidratos, gorduras, fibras e fonte dos dados.

### 5.2 Base nutricional

A base TACO é a fonte inicial candidata para alimentos e preparações comuns no Brasil. A atribuição e os termos aplicáveis deverão ser respeitados.

Open Food Facts poderá ser avaliada posteriormente para produtos industrializados, marcas e leitura de códigos de barras. Antes de importar ou redistribuir dados, a equipe deverá revisar os termos e licenças aplicáveis, inclusive as obrigações da ODbL e das licenças de conteúdo/imagens.

O catálogo deverá distinguir alimentos genéricos de produtos de marca e armazenar a fonte de cada registro.

### 5.3 Porções e conversões

As porções são específicas de cada alimento. Uma medida em mililitros não deve ser convertida para gramas sem densidade ou conversão validada para aquele alimento.

A estrutura deverá suportar unidades, gramas, mililitros e medidas caseiras, sempre com o equivalente em massa ou volume e a regra de conversão correspondente.

### 5.4 Resumo e metas

O usuário poderá acompanhar:

- calorias consumidas;
- proteínas, carboidratos e gorduras;
- fibras e outros nutrientes disponíveis;
- comparação com metas vigentes;
- histórico diário e semanal.

Metas nutricionais deverão ter período de vigência. Não poderá haver metas conflitantes ou vigências sobrepostas para a mesma dimensão e usuário.

Objetivos gerais (por exemplo, manutenção, emagrecimento ou ganho de massa) são conceitos diferentes dos valores numéricos de metas nutricionais.

### 5.5 Planejamento e hidratação

Planejamento alimentar, refeições salvas, lista de compras e acompanhamento de hidratação são extensões planejadas, mas não fazem parte do primeiro corte do MVP. Quando implementados, refeições de um plano devem ser modeladas separadamente das refeições efetivamente consumidas.

## 6. Inteligência artificial — etapa posterior

Uma integração com Google Gemini ou serviço equivalente poderá facilitar o registro alimentar por linguagem natural.

Exemplo: “No almoço comi 150 g de arroz, 100 g de feijão, dois ovos e 120 g de frango grelhado”.

Fluxo desejado:

1. O usuário envia uma descrição.
2. A IA identifica alimentos, quantidades e preparações informadas.
3. O backend valida e normaliza a resposta estruturada.
4. A base nutricional fornece os valores de referência.
5. O backend calcula os nutrientes.
6. O usuário revisa e confirma.
7. Os itens são persistidos no histórico.

A IA não será a fonte oficial de calorias ou nutrientes. Quando a descrição for ambígua, o usuário será solicitado a esclarecer ou confirmar uma estimativa identificada como tal.

Antes da integração, deverão ser definidos consentimento explícito para envio a terceiros, limites de uso por usuário, validação de schema da resposta, timeout, tratamento de falhas e minimização de dados enviados.

## 7. Objetivos e acompanhamento

O produto poderá reunir indicadores de treinamento e nutrição sem misturar suas regras de negócio:

- frequência de treino;
- histórico de sessões;
- evolução de cargas;
- medidas corporais;
- consumo nutricional;
- metas e progresso;
- estimativas de energia consumida e gasta.

Peso, altura e demais medidas devem ser registrados com data e unidade. A idade não será armazenada como valor estático: o perfil guarda data de nascimento e a idade é calculada quando necessária.

## 8. MVP e evolução

### MVP — primeira versão funcional

1. Cadastro, autenticação e perfil.
2. Catálogo inicial com 30 a 50 variações de exercícios.
3. Fichas e organização de dias.
4. Prescrição de séries e registro de sessões.
5. Histórico com snapshots.
6. Registro offline de treino e sincronização idempotente.
7. Refeições manuais.
8. Base TACO inicial.
9. Metas nutricionais e resumo diário.
10. Exportação e exclusão de conta.

### Depois do MVP

- integração com Gemini;
- visualizador 3D em tempo real;
- vídeos e animações ampliadas;
- Open Food Facts e leitura de código de barras;
- planos alimentares e refeições salvas;
- lista de compras;
- hidratação;
- análises e recomendações mais avançadas.

## 9. Princípios do produto

- Clareza para iniciantes, sem remover a profundidade necessária para usuários experientes.
- Valores nutricionais provenientes de fontes rastreáveis.
- Demonstrações visuais associadas à variação correta.
- Histórico preservado por snapshots.
- Dados particulares isolados por usuário.
- Segurança e privacidade desde o início.
- Funcionalidades avançadas adicionadas sem comprometer o núcleo do produto.
