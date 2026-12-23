# VIGORA — Modelo de dados e revisão do banco

## 1. Objetivo e estado

Este documento orienta a modelagem relacional antes da criação das entidades JPA.

**Estado desta entrega:** esta branch adiciona o baseline SQL V1–V7 em src/main/resources/db/migration, com 35 tabelas. O catálogo de seeds contém 20 famílias de exercícios, 38 variações, 16 grupos musculares e 27 equipamentos. O DBML correspondente está em docs/database/fitness-api-erd.dbml. A validação real em MySQL 8.4 será executada pelo GitHub Actions e precisa passar antes da aprovação do baseline.

A nomenclatura SQL de trabalho utiliza snake_case em português. Os nomes definitivos devem ser uniformes em todas as migrations, entidades e documentação.

## 2. Domínios e entidades lógicas

### 2.1 Identidade e conta

| Tabela | Responsabilidade |
|---|---|
| usuarios | Identidade, credenciais e estado da conta |
| perfis | Nome, data de nascimento, preferências e fuso horário |
| papeis | Papéis disponíveis, incluindo USER e ADMIN |
| usuario_papeis | Associação N:N entre usuários e papéis |
| refresh_tokens | Tokens renováveis, hash, expiração e revogação |
| password_reset_tokens | Recuperação de acesso, expiração e uso único |
| consentimentos_usuario | Finalidade, versão, data e revogação de consentimento |
| restricoes_alimentares | Restrições declaradas pelo usuário, com origem e observações |
| objetivos_usuario | Objetivos gerais de treinamento, nutrição ou gerais |
| medidas_corporais | Histórico datado de peso e medidas |
| solicitacoes_exportacao_dados | Solicitações de exportação dos dados do titular |
| solicitacoes_exclusao_conta | Solicitações de exclusão da conta, preservadas para auditoria |

A idade não deve ser persistida como valor fixo. O perfil armazena data de nascimento; a idade é calculada para a data relevante.

### 2.2 Catálogo de exercícios

| Tabela | Responsabilidade |
|---|---|
| grupos_musculares | Grupos musculares catalogados |
| equipamentos | Equipamentos oficiais |
| exercicios | Exercícios oficiais ou particulares |
| variacoes_exercicios | Variações específicas de execução |
| variacao_equipamentos_auxiliares | Equipamentos auxiliares associados à variação |
| variacao_grupos_musculares | Relação com papel primário, secundário ou estabilizador |
| midias_variacao | Referências para vídeo, imagem, modelo e animação associadas à variação |

Um exercício poderá possuir várias variações. Cada variação deverá apontar para exatamente um equipamento principal e poderá possuir equipamentos auxiliares adicionais. Cada variação poderá trabalhar vários grupos musculares.

A mídia deve ser associada à variação específica, não apenas ao nome genérico do exercício. Arquivos grandes ficam fora do banco; armazenar URL/chave do objeto, tipo, versão, status e metadados.

### 2.3 Fichas e sessões

| Tabela | Responsabilidade |
|---|---|
| fichas_treino | Fichas pertencentes ao usuário |
| dias_treino | Dias/divisões dentro da ficha |
| exercicios_treino | Variações e ordem dos exercícios planejados |
| prescricoes_series | Prescrição planejada por série |
| sessoes_treino | Sessão efetivamente iniciada/realizada |
| exercicios_sessao | Variações executadas na sessão |
| prescricoes_sessao | Snapshot da prescrição da ficha no momento da sessão |
| series_sessao | Execução real: repetições, carga, duração e distância |


A ficha e a sessão devem referenciar a variação concreta (variacao_id), não apenas o exercício genérico.

A prescrição deve permitir diferentes séries para o mesmo exercício, incluindo faixa de repetições, carga-alvo, descanso, duração e distância. A execução real registra os valores realmente realizados.

### 2.4 Nutrição

| Tabela | Responsabilidade |
|---|---|
| fontes_nutricionais | Fonte, licença, versão e atribuição |
| alimentos | Alimentos genéricos ou produtos de marca |
| nutrientes | Catálogo de nutrientes e unidades |
| alimento_nutrientes | Valores de nutrientes por base de referência |
| porcoes_alimentos | Porções e conversões próprias de cada alimento |
| refeicoes | Refeições realmente registradas pelo usuário |
| itens_refeicao | Alimentos e quantidades consumidas, com snapshot |
| metas_nutricionais | Metas quantitativas com vigência |

Planejamento alimentar, refeições salvas, itens de plano, lista de compras, hidratação e interações com IA poderão ser adicionados em versões posteriores. Ao modelar planejamento, criar explicitamente uma entidade de refeições do plano (por exemplo, plano_refeicoes) entre plano e itens planejados.

## 3. Relacionamentos essenciais

- Usuário 1:N fichas, sessões, medidas e refeições.
- Usuário N:N papéis.
- Usuário 1:N objetivos gerais, medidas corporais, solicitações de exportação e solicitações de exclusão.
- Exercício 1:N variações.
- Exercício 1:N variações particulares vinculadas ao exercício oficial também são permitidas.
- Variação N:N grupos musculares, com papel do músculo.
- Variação 1:N midias_variacao.
- Variação N:N grupos musculares via variacao_grupos_musculares, com papel e prioridade.
- Cada variação possui exatamente um equipamento principal por FK obrigatória e pode ter zero ou mais equipamentos auxiliares em variacao_equipamentos_auxiliares.
- Ficha 1:N dias; dia 1:N exercícios; exercício da ficha 1:N prescrições por série.
- Sessão 1:N exercícios; exercício da sessão 1:N séries executadas.
- Sessão deve manter snapshots da variação e prescrição relevantes.
- Alimento N:N nutrientes via alimento_nutrientes.
- Alimento 1:N porções.
- Refeição 1:N itens; cada item referencia alimento e preserva snapshot nutricional.
- Usuario 1:N metas_nutricionais com períodos de vigência; metas podem referenciar um objetivos_usuario.

As FKs devem refletir propriedade e limites de acesso. A autorização por usuário será verificada no service, mesmo quando o ID relacionado existir.

## 4. Correções do schema incorporadas e regras pendentes na aplicação

Os pontos encontrados na revisão do banco foram incorporados às migrations versionadas V1–V16. Regras que dependem de transações e contexto do usuário são aplicadas pelos services/repositories e cobertas por testes unitários, integração MySQL e HTTP.

### 4.1 Exclusão de usuário e FKs

As FKs preservam a relação entre exercício e variação. A exclusão de conta é orquestrada por AccountService/AccountRepository em uma única transação, nesta ordem:

1. Excluir sessões do usuário.
2. Excluir fichas de treino do usuário.
3. Excluir variações pertencentes ao usuário.
4. Excluir exercícios pertencentes ao usuário.
5. Excluir o usuário.

AccountDeletionIntegrationTest exercita a exclusão pelo serviço com perfil, medidas, objetivos, consentimentos, fichas, sessões, exercício/variação particulares, alimentos e refeições dependentes. A transação mantém o registro operacional de exclusão com usuário desvinculado. A política legal de retenção, anonimização e prazos de eliminação ainda precisa ser aprovada para produção.

### 4.2 Unicidade do catálogo oficial e particular

V2 cria a coluna gerada proprietario_escopo_id, que converte proprietário nulo em UUID zero reservado. Índices únicos usam essa coluna para impedir duplicatas no catálogo oficial, sem impedir registros particulares com o mesmo slug em seu próprio escopo.

O UUID zero é reservado e não pode ser atribuído a um usuário real. Exercícios e variações possuem escopos de propriedade independentes. Uma variação particular poderá ser vinculada a um exercício oficial.

ExerciseCatalogService valida o escopo do proprietário do exercício pai antes de criar ou alterar variações particulares; os testes de catálogo exercitam isolamento entre usuários.

### 4.3 Duração e distância

V3 inclui duracao_segundos e distancia_m nas tabelas prescricoes_series, prescricoes_sessao e series_sessao. Os campos são opcionais para exercícios em que não se aplicam e possuem validações de valores não negativos.

### 4.4 Estimativa de calorias

V2 inclui MET em variacoes_exercicios. V3 preserva met_snapshot no exercício da sessão, peso_kg_snapshot e calorias_estimadas na sessão. Esses valores devem ser capturados no momento da execução para não alterar o histórico caso o cadastro do exercício ou o peso do perfil seja atualizado.

O MET somente deve ser preenchido com referência validada; a estimativa não representa medição individual exata.

### 4.5 Prescrições sem duplicidade

exercicios_sessao não possui prescricao_snapshot. A prescrição histórica é armazenada em prescricoes_sessao, evitando duas representações divergentes do mesmo dado.

### 4.6 Constraints de carga e medidas

V3 aplica CHECK de carga_alvo_kg não negativa em prescricoes_series e prescricoes_sessao, além de validações para duração, distância, RPE, RIR e valores de esforço.

### 4.7 Equipamento principal e acessórios

Cada variação exige exatamente um equipamento principal por FK não nula. Equipamentos auxiliares são associados separadamente pela tabela variacao_equipamentos_auxiliares. V6 e V7 incluem o catálogo inicial e as primeiras associações de acessórios.

### 4.8 Reordenação

A alteração de posições que possuem constraint UNIQUE deve ser realizada pelo service em uma transação. O service deverá mover os registros para posições temporárias e depois aplicar as posições finais para evitar colisões intermediárias.

### 4.9 Concorrência de sessões e metas

O schema impõe no máximo uma sessão EM_ANDAMENTO por usuário por meio de coluna gerada e índice único.

A prevenção de metas nutricionais com períodos sobrepostos depende de validação transacional com bloqueio apropriado no módulo nutrition. Uma validação apenas no controller não é suficiente.

### 4.10 Seeds e DBML

V5 identifica a fonte TACO e cadastra os nutrientes principais. V6 cadastra 16 grupos musculares, 27 equipamentos, 20 famílias de exercícios e 38 variações, com seus grupos musculares. V7 relaciona os primeiros equipamentos auxiliares.

O DBML em docs/database/fitness-api-erd.dbml foi reconciliado com o SQL: 39 tabelas e 48 relacionamentos/FKs nas migrations V1–V16. A correspondência de nomes de tabelas foi verificada contra todos os CREATE TABLE. O SQL permanece a fonte de verdade.

O workflow .github/workflows/database-migrations.yml executa as migrations em MySQL 8.4 vazio e verifica catálogo, unicidade, backfill de e-mail, índice de hash, sessão ativa e ordem transacional de exclusão.

## 5. Conversão de porções

Cada porção pertence a um alimento. Não existe conversão universal de ml para g.

- Gramas: massa consumida.
- Mililitros: volume consumido.
- Unidade/colher/fatia: equivalência específica daquele alimento.
- Conversão de volume para massa: usar densidade ou equivalência documentada para o alimento.

Não inferir densidade de um alimento a partir de outro.

## 6. Snapshots nutricionais

No registro de consumo, armazenar pelo menos:

- quantidade e unidade informadas;
- massa/volume normalizados quando possível;
- kcal;
- proteína;
- carboidrato;
- gordura;
- fibra;
- fonte nutricional;
- identificador ou versão do registro de referência, quando disponível.

Se a base nutricional for atualizada, itens de refeições já registrados continuam com os valores originais.

## 7. Soft delete e histórico

Definir por tabela se o registro poderá ser excluído, arquivado ou anonimizado. Fichas e variações podem utilizar exclusão lógica quando for necessário preservar referências. Sessões e itens históricos não devem ser apagados como efeito colateral de uma edição de ficha.

A exclusão da conta deve seguir uma política aprovada e testada, conciliando direitos do usuário e eventuais obrigações de retenção.

## 8. Estratégia de migrations

Antes da primeira aplicação em ambiente compartilhado, ajustar o baseline diretamente e validar tudo a partir de um banco vazio. Depois de publicada ou aplicada em ambiente cujos dados precisam ser preservados, não editar uma migration antiga: criar uma nova versão Flyway.

Status de validação no HEAD desta entrega:

- [x] FKs e índices revisados nas migrations e reconciliados com o DBML.
- [x] Constraints estruturais executadas em MySQL 8.4 por migrations limpas e verificações dedicadas.
- [x] Seeds do catálogo aplicados em banco vazio; contagens TACO e unicidade de catálogo oficial/particular verificadas.
- [x] Exclusão de usuário com dados dependentes exercitada via AccountService em teste de integração MySQL; exportação confirma presença dos dados pessoais e ausência de senha/tokens.
- [x] Unicidade do catálogo oficial e de variações particulares verificada na CI.
- [x] Validação de carga, duração, distância, RPE/RIR e faixas de repetições coberta por Bean Validation e testes.
- [x] Snapshots de treino e nutrição protegidos por testes de integração.
- [x] Teste concorrente MySQL: duas criações simultâneas de sessão resultam em uma única sessão ativa; duas metas com períodos sobrepostos resultam em um único commit.
- [x] DBML reconciliado com 39 tabelas e 48 FKs das migrations V1–V16.
- [x] Migrations executadas em banco MySQL 8.4 vazio por CI.



## 9. Fontes e licenças de dados

- TACO: avaliar a base oficial do NEPA/UNICAMP, registrar atribuição e versão.
- Open Food Facts: avaliar como fonte posterior para produtos e marcas; revisar ODbL e demais licenças aplicáveis antes de redistribuir dados ou imagens.

A aplicação deve guardar a origem de cada informação nutricional e não remover atribuições exigidas pela fonte.
