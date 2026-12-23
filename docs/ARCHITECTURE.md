# VIGORA — Arquitetura do backend

## 1. Estado atual e estado-alvo

Este documento descreve decisões planejadas. Ele não declara que os módulos já estejam implementados.

### Scaffold atualmente versionado

Na branch principal analisada:

- Spring Boot 4.2.1 e Java 21 declarados no pom.xml;
- Maven Wrapper presente;
- starters de Actuator, Data JPA, Flyway, Security, Validation e WebMVC;
- driver MySQL e flyway-mysql;
- Lombok;
- classe inicial FitnessApiApplication;
- configuração mínima application.yaml;
- teste gerado contextLoads.

A classe inicial está atualmente em com.fitness.fitness_api. A configuração YAML contém apenas spring.application.name: fitness-api.

Esta branch adiciona o baseline relacional V1–V7 em src/main/resources/db/migration: 35 tabelas e seeds iniciais de 20 exercícios, 38 variações, 16 grupos musculares e 27 equipamentos. O workflow de CI valida o SQL em MySQL 8.4; o resultado desse workflow deve ser conferido no Pull Request.

Ainda não há módulos Java de domínio, entidades JPA, repositories, services ou controllers de negócio. A classe inicial permanece no pacote gerado com.fitness.fitness_api até uma refatoração própria.

## 2. Stack definida

| Componente | Definição |
|---|---|
| Linguagem | Java 21 |
| Framework | Spring Boot 4.2.1 |
| API | Spring MVC / spring-boot-starter-webmvc |
| Persistência | Spring Data JPA e Hibernate |
| Segurança | Spring Security |
| Validação | Jakarta Bean Validation |
| Banco | MySQL 8.4 LTS |
| Migrations | Flyway + flyway-mysql |
| Build | Maven Wrapper |
| Testes | JUnit, Spring Boot Test e Testcontainers |
| Observabilidade | Spring Boot Actuator |
| Cliente | Aplicativo Android separado, React Native + Expo + TypeScript |

A configuração real de conexão, credenciais e migrations deve ser adicionada em uma mudança própria, usando variáveis de ambiente. Segredos não podem ser versionados.

## 3. Estilo arquitetural: monólito modular

A aplicação será um monólito modular. Os módulos serão implantados como uma única API inicialmente, porém suas regras, modelos e responsabilidades permanecerão isolados.

Estrutura-alvo ilustrativa:

    com.vigora
    ├── identity
    │   ├── api
    │   ├── application
    │   ├── domain
    │   └── infrastructure
    ├── training
    │   ├── catalog
    │   ├── workout
    │   └── session
    ├── nutrition
    │   ├── food
    │   ├── meal
    │   └── goals
    ├── ai
    └── shared
        ├── api
        ├── security
        ├── persistence
        └── observability

A estrutura exata pode evoluir após o DER e os primeiros casos de uso. O princípio obrigatório é separar os módulos:

- identity: usuários, perfis, papéis, autenticação, tokens, consentimentos e ciclo de vida da conta.
- training: catálogo de exercícios, variações, músculos, equipamentos, fichas, prescrições, sessões e evolução.
- nutrition: alimentos, fontes, nutrientes, porções, refeições, itens consumidos e metas.
- ai: integração externa futura, interpretação estruturada e limites de uso.
- shared: componentes transversais pequenos e estáveis, sem concentrar regras de domínio.

### Regras de dependência

1. Um módulo não acessa diretamente repositories ou entidades internas de outro módulo.
2. A comunicação ocorre por interfaces de aplicação, serviços públicos, contratos ou eventos internos bem definidos.
3. Não criar microsserviços nesta fase.
4. Evitar um pacote common que se torne depósito de regras de negócio.
5. DTOs de API não devem ser usados como entidades JPA.

## 4. Convenções de API

Todos os endpoints externos devem usar prefixo versionado: /api/v1.

Exemplos planejados:

| Área | Exemplos |
|---|---|
| Autenticação | POST /api/v1/auth/register, /login, /refresh, /logout |
| Conta | GET /api/v1/users/me, DELETE /api/v1/users/me |
| Exercícios | GET /api/v1/exercises, GET /api/v1/exercises/{id}/variations |
| Fichas | GET/POST /api/v1/workouts, /workouts/{id}/days |
| Sessões | POST /api/v1/training-sessions, detalhe, finalização e histórico |
| Alimentos | GET /api/v1/foods, pesquisa e alimentos particulares |
| Refeições | POST /api/v1/meals, consulta, alteração e exclusão |
| Nutrição | resumo diário, metas e histórico |

Os contratos detalhados serão definidos junto de cada módulo. Listagens devem ser paginadas, com parâmetros consistentes como page, size e sort.

### Erros padronizados

A API deve retornar um formato consistente, preferencialmente alinhado ao Problem Details (RFC 9457), acrescentando identificador de correlação e detalhes de validação quando aplicáveis. Não expor stack traces, SQL ou detalhes internos ao cliente.

## 5. Persistência e banco de dados

- MySQL 8.4 LTS é a versão-alvo.
- Flyway é a única autoridade para mudanças de schema.
- Hibernate deve usar ddl-auto=validate em ambientes integrados; nunca update em produção.
- Preferir UUIDs para identificadores sincronizados com o app.
- Definir índices, FKs, constraints e política de exclusão por tabela.
- Registrar datas como instantes UTC e apresentar resumos no fuso do usuário.
- Separar catálogo reutilizável de ocorrências históricas.
- Preservar snapshots de prescrições e valores nutricionais.

### Catálogo e propriedade

Exercícios oficiais terão proprietário nulo; exercícios particulares terão proprietário associado ao usuário. Variações particulares também poderão pertencer a um usuário mesmo quando o exercício pai for oficial.

Em MySQL, um índice UNIQUE que inclua uma coluna nullable não impede todas as duplicatas desejadas para registros oficiais. A implementação deverá usar uma chave de escopo não nula — por exemplo, uma coluna gerada baseada em COALESCE(proprietario_usuario_id, UUID_ZERO) — e um índice único compatível. O UUID zero será reservado e nunca poderá ser atribuído a uma conta real.

## 6. Histórico, snapshots e exclusões

### Treinamento

- Fichas contêm exercícios e prescrições planejadas.
- Sessões contêm cópias dos dados relevantes no momento da execução.
- Prescrições da sessão devem ter uma única representação canônica; não manter snapshots redundantes em tabelas diferentes.
- Registros históricos não podem ser alterados pela edição futura do catálogo ou da ficha.

A reordenação de itens que possuam índice UNIQUE deverá ocorrer dentro de transação, usando valores temporários para evitar colisão intermediária.

### Nutrição

Cada item de refeição consumida deverá preservar quantidade, unidade, gramas/ml normalizados quando aplicável, kcal, proteínas, carboidratos, gorduras, fibras e fonte nutricional usados no momento do registro.

Atualizar o catálogo de alimentos não pode recalcular automaticamente refeições antigas.

### Exclusão de conta

A exclusão deverá ser orquestrada por serviço transacional e seguir a política de retenção definida para cada tipo de dado. A sequência precisa considerar sessões, fichas, variações e exercícios particulares para não violar FKs.

A implementação final deverá conciliar exclusão efetiva, obrigações legais de retenção e anonimização quando aplicável. Não confiar em cascatas implícitas sem revisão das consequências.

## 7. Sincronização offline

O uso em academias pode ocorrer com conectividade ruim. O aplicativo deverá manter uma fila local (SQLite) e gerar UUIDs estáveis para sessões, exercícios executados e séries.

A API deverá suportar:

- criação idempotente por UUID ou chave de idempotência;
- reenvio seguro após timeout;
- identificação de registros já sincronizados;
- timestamps de criação no servidor;
- política explícita de conflito;
- isolamento por usuário;
- sincronização incremental.

O backend não deve presumir que o relógio do Android é correto. Para relatórios diários, considerar o fuso configurado no perfil e converter instantes para a data local do usuário.

## 8. Regras de cálculo

### Gasto estimado

kcal = MET × 3,5 × peso_kg ÷ 200 × minutos

O MET virá de referência cadastrada para a atividade/variação. O peso utilizado deverá ser preservado em snapshot na sessão. O resultado é uma estimativa.

### Metas nutricionais

Metas numéricas terão início e fim de vigência. A aplicação deverá impedir sobreposição de períodos incompatíveis para o mesmo usuário e dimensão. A validação deve ser transacional e protegida contra concorrência.

Limites de segurança, elegibilidade por idade e regras nutricionais deverão ser definidos e revisados antes de liberar cálculos automáticos ou sugestões individualizadas.

## 9. Segurança, privacidade e LGPD

- Senhas com algoritmo de hash apropriado, nunca em texto puro.
- Access tokens curtos e refresh tokens rotacionados, com revogação e armazenamento seguro.
- Papéis explícitos, incluindo USER e ADMIN.
- Autorização por recurso e proprietário; nunca confiar apenas no ID enviado pelo cliente.
- Tokens de recuperação com uso único, expiração e armazenamento seguro.
- Registro de consentimento com finalidade e versão do termo.
- Consentimento específico e revogável para envio de dados a serviços de IA.
- Minimização dos dados transmitidos a terceiros.
- Exportação e exclusão de conta.
- Logs sem senhas, tokens, dados nutricionais detalhados ou outras informações sensíveis.
- Segredos exclusivamente em variáveis de ambiente ou secret manager.

Dados relacionados à saúde podem ser dados pessoais sensíveis. A política de retenção, base legal, transparência, direitos do titular e controles de acesso deverão ser avaliados antes da produção.

## 10. Testes e qualidade

Os testes acompanham cada módulo, não devem ficar concentrados em uma fase final.

Mínimo esperado:

- testes unitários de regras de domínio;
- testes de integração com MySQL real via Testcontainers;
- testes de migrations do Flyway desde banco vazio;
- testes de constraints, índices e exclusão;
- teste de isolamento: um usuário não acessa dados de outro;
- testes de idempotência e reenvio offline;
- testes de cálculos e snapshots;
- testes de rotação/revogação de tokens;
- testes de concorrência para sessão ativa e metas;
- build e testes automatizados no GitHub Actions.

## 11. Infraestrutura e ambientes

Antes da publicação, definir:

- ambientes local, CI/teste e produção;
- hospedagem do backend;
- hospedagem do MySQL 8.4 LTS;
- armazenamento de mídia e CDN;
- backups automáticos e retenção;
- teste periódico de restauração;
- monitoramento, logs e health checks;
- política de migração e rollback;
- gestão de secrets.

O banco não deve estar exposto publicamente sem necessidade. O backend é o único componente da aplicação autorizado a acessar o banco remotamente.

## 12. Migrations

O baseline inicial V1–V7 está sendo adicionado nesta branch e deve ser revisado e validado pelo workflow MySQL 8.4 antes de qualquer aplicação em ambiente compartilhado.

Como o baseline ainda não foi aplicado em ambiente que precise preservar dados, correções podem ser feitas diretamente nestas migrations durante a revisão. Depois de aprovado e aplicado em ambiente compartilhado ou persistente, não editar arquivos antigos: criar uma nova versão Flyway.

O DBML deve ser regenerado ou reconciliado a partir do SQL aprovado, para evitar divergência entre diagrama e implementação.
