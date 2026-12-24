# VIGORA — Arquitetura do backend

## 1. Estado atual da implementação

Este documento descreve o código presente nas branches encadeadas das PRs #8 e #9. A integração dessas PRs com a `main` deve respeitar a ordem documentada nas próprias PRs; até o merge, não se deve presumir que os endpoints delas estejam disponíveis na branch principal.

O backend está implementado como uma API Java 21 / Spring Boot 4.2.1, com monólito modular, autenticação JWT, autorização por permissões, persistência MySQL 8.4, migrations Flyway V1–V16 e CI em GitHub Actions.

Módulos implementados:

- **identity:** cadastro/verificação de e-mail, login, access/refresh tokens, recuperação de senha, rate limiting, papéis/permissões, perfil, medidas, objetivos gerais, restrições alimentares, consentimentos, exportação e exclusão de conta.
- **training:** catálogo oficial e particular de exercícios/variações, músculos e equipamentos, fichas/dias/exercícios planejados, prescrições, sessões, sincronização idempotente, histórico e snapshots.
- **nutrition:** alimentos oficiais TACO e particulares, nutrientes, porções, conversões, refeições/itens, snapshots nutricionais, metas com vigência e resumo diário.
- **shared:** contratos HTTP e componentes transversais pequenos, como Problem Details.

A classe de entrada permanece em `com.fitness.fitness_api.FitnessApiApplication`. Os pacotes atuais são organizados por funcionalidade em `com.fitness.fitness_api.identity`, `training`, `nutrition` e `shared`; não existe um pacote `com.vigora` separado.

## 2. Stack

| Componente | Definição |
|---|---|
| Linguagem | Java 21 |
| Framework | Spring Boot 4.2.1 |
| API | Spring MVC / WebMVC |
| Persistência | Spring Data JPA para identidade e JDBC parametrizado nos repositories SQL |
| Segurança | Spring Security + OAuth2 Resource Server JWT |
| Validação | Jakarta Bean Validation |
| Banco | MySQL 8.4 |
| Migrations | Flyway + flyway-mysql |
| Build | Maven Wrapper |
| Testes | JUnit 5, Spring Boot Test, Mockito, MockMvc e MySQL 8.4 |
| Observabilidade | Spring Boot Actuator / health |

A aplicação usa `ddl-auto=validate`, `open-in-view=false` e timezone UTC em JDBC/Hibernate. Credenciais e segredos são fornecidos por variáveis de ambiente; nenhum segredo de produção deve ser versionado.

## 3. Estilo arquitetural: monólito modular

Os módulos são implantados como uma única API, mas suas regras e responsabilidades são separadas por pacote de funcionalidade.

Estrutura real simplificada:

    com.fitness.fitness_api
    ├── identity
    │   ├── controller
    │   ├── domain
    │   ├── dto
    │   ├── exception
    │   ├── repository
    │   ├── security
    │   └── service
    ├── training
    │   ├── controller
    │   ├── dto
    │   ├── repository
    │   └── service
    ├── nutrition
    │   ├── controller
    │   ├── dto
    │   ├── exception
    │   ├── repository
    │   └── service
    └── shared
        └── api

Responsabilidades:

- **controllers:** contratos HTTP, autenticação do request, validação de DTOs e códigos de resposta; não concentram regras de negócio.
- **services:** casos de uso, validações de domínio, ownership, orquestração e limites transacionais.
- **repositories:** persistência, SQL parametrizado, bloqueios e consultas específicas do domínio.
- **DTOs:** contratos de entrada/saída; não são entidades de persistência.
- **domain/security:** entidades de identidade, papéis, permissões e configuração de autenticação.

Regras de dependência:

1. Um módulo não deve acessar diretamente repositories ou entidades internas de outro módulo; dependências entre módulos devem ocorrer por contratos/casos de uso públicos.
2. Controllers devem permanecer finos; regras precisam ser testáveis sem camada HTTP.
3. Não criar microsserviços nesta fase.
4. Evitar um pacote `common` que concentre regras de negócio.
5. Toda escrita com recurso pertencente ao usuário deve validar o proprietário dentro do service/repository, não apenas confiar no ID recebido.

## 4. Convenções de API

Todos os endpoints externos ficam sob `/api/v1`. Listagens paginadas usam `page` e `size`, com limites máximos para evitar respostas sem limite. Erros de domínio e validação usam Problem Details, sem expor SQL, stack trace ou credenciais.

Principais contratos:

| Área | Exemplos |
|---|---|
| Identidade | `POST /auth/register`, `/auth/email/verification/request`, `/auth/email/verification/confirm`, `/auth/login`, `/auth/refresh`, `/auth/logout` |
| Recuperação | `POST /auth/password/forgot`, `POST /auth/password/reset` |
| Conta | `GET /users/me`, exportação de dados e `DELETE /users/me` |
| Catálogo de treino | `GET /exercises`, variações, equipamentos e grupos musculares |
| Fichas | `/workouts`, `/workout-days`, `/workout-exercises`, incluindo edição e reordenação |
| Sessões | `POST /training-sessions/sync`, detalhe, conclusão, cancelamento e histórico |
| Nutrição | `/nutrition/foods`, `/nutrition/meals`, `/nutrition/goals`, `/nutrition/summary/daily` |

O cadastro cria a conta como `PENDENTE` e não emite tokens antes da confirmação do e-mail. Login, emissão/rotação de refresh tokens e recuperação de senha exigem uma conta ativa com `email_verificado_em` preenchido.

## 5. Persistência e banco de dados

- MySQL 8.4 é a versão-alvo.
- Flyway é a única autoridade para mudanças de schema.
- Migrations versionadas V1–V16 são executadas em ordem numérica desde banco vazio.
- Hibernate usa `ddl-auto=validate`; não usar `update` em produção.
- UUIDs são usados para identificadores sincronizados com o aplicativo.
- Datas persistidas como instantes UTC; resumos diários são calculados no fuso do usuário.
- O ERD em `docs/database/fitness-api-erd.dbml` está reconciliado com as 39 tabelas e 48 FKs das migrations atuais; SQL é a fonte de verdade.

### Catálogo e propriedade

Exercícios/variações oficiais têm proprietário nulo; registros particulares têm proprietário autenticado. Exercícios e variações possuem escopos independentes, permitindo que uma variação particular estenda um exercício oficial. Índices únicos e validações de service impedem duplicatas e acesso a registros particulares de outro usuário.

## 6. Histórico, snapshots e exclusões

### Treinamento

Fichas contêm exercícios e prescrições planejadas. Sessões preservam nome de ficha/dia, exercício/variação, equipamento, músculos, instruções, MET, peso e prescrições existentes no momento da execução. Séries preservam carga, repetições, descanso, duração, distância, RPE/RIR e horário de conclusão.

Editar ficha, prescrição, variação ou catálogo não reescreve sessões já registradas. Reordenações com índice UNIQUE são executadas dentro de transação por faixa temporária de posições.

### Nutrição

Cada item de refeição preserva quantidade/unidade, gramas/ml normalizados quando disponíveis, energia, macros, sódio, nutrientes ausentes e fonte/versão. Alterar alimento ou fonte TACO não recalcula refeições históricas. A edição da refeição substitui os itens/snapshots atomicamente e preserva o fuso original da gravação.

Metas nutricionais têm início/fim de vigência. Criação/edição/encerramento valida períodos sob lock transacional por usuário.

### Exclusão e exportação de conta

Exportação reúne dados de identidade, perfil, medidas, objetivos, consentimentos, fichas, sessões, exercícios/variações particulares, alimentos, refeições, snapshots e metas, sem incluir hash de senha ou tokens de autenticação.

Exclusão exige a senha atual e orquestra em uma única transação a remoção de sessões, fichas, variações e exercícios particulares antes da conta; dados dependentes de perfil/nutrição são removidos por FK. Um registro operacional de exclusão permanece sem vínculo com a conta removida. A retenção legal/anonimização final precisa ser aprovada para o ambiente real.

## 7. Sincronização offline

A API suporta sessões com UUIDs gerados pelo cliente e sincronização idempotente. O mesmo UUID com o mesmo payload retorna a sessão já persistida; reutilizar UUID com conteúdo diferente retorna conflito. O banco garante no máximo uma sessão `EM_ANDAMENTO` por usuário e o service valida variações, ownership, ordens e referências da ficha/dia.

O backend não trata o relógio Android como fonte única confiável. Timestamps são persistidos em UTC; a data local de resumos considera o fuso configurado no perfil.

O contrato atual é um snapshot completo por sessão. Sincronização incremental/conflit merge, upload de mídias e analytics avançado são incrementos posteriores.

## 8. Regras de cálculo

Estimativa de energia de treino:

\[
\text{kcal} = \text{MET} \times 3{,}5 \times \text{peso}_{kg} \div 200 \times \text{minutos}
\]

MET vem de referência cadastrada/validada; peso e MET são preservados no snapshot. Se faltarem dados validados, o resultado permanece nulo em vez de inventar zero. A estimativa não representa medição individual exata.

Valores nutricionais vêm do catálogo/fonte registrada; IA não é a fonte oficial de calorias ou nutrientes.

## 9. Segurança e privacidade

- BCrypt para senhas; entradas acima do limite de bytes do BCrypt são rejeitadas.
- Access tokens curtos e refresh tokens opacos, armazenados como SHA-256, rotacionados sob lock e com revogação de família em replay.
- Verificação de e-mail com token aleatório de 256 bits, persistido somente como hash, uso único e expiração.
- Recuperação de senha com token de uso único, expiração e bloqueio para contas não verificadas.
- Rate limiting compartilhado via MySQL; HMAC-SHA256 impede persistir e-mail/IP em texto puro nos buckets.
- Autorização por papéis/permissões e ownership por recurso.
- CORS com allowlist de origens exatas; vazio por padrão.
- SQL parametrizado; erros não expõem stack trace, SQL ou segredos.
- Exportação não inclui hashes/sessões de autenticação; exclusão exige senha atual.
- Logs não devem incluir Authorization, senhas, refresh tokens ou tokens de recuperação/verificação.
- JWT_SECRET e credenciais SMTP somente em secret manager/variáveis de ambiente.

O access token já emitido permanece válido até a expiração curta (padrão 15 minutos); em exclusão/bloqueio, refresh tokens são revogados, mas a revogação imediata de JWT access exigiria uma estratégia adicional de denylist/versionamento consultada por request.

## 10. Testes e qualidade

A suíte combina:

- testes unitários de serviços, cálculos, DTOs e regras;
- integração MySQL para ownership, FKs, snapshots, exclusão, tokens, metas e concorrência;
- testes HTTP com MockMvc, cadeia real de Spring MVC/Security e JWT assinado;
- validação de migrations em MySQL 8.4 vazio;
- GitHub Actions em PRs, com Java 21, Maven `clean verify` e migrations V1–V16.

Os testes concorrentes abrem transações separadas para disputar criação de sessão ativa e metas com períodos sobrepostos. Testes de integração de conta cobrem exportação sem segredos e exclusão com registros dependentes de múltiplos módulos.

## 11. Infraestrutura e requisitos antes da produção

O código não provisiona automaticamente serviços externos. Antes do lançamento real, configurar e testar:

- SMTP e remetente verificado, URL HTTPS de confirmação e recuperação;
- HTTPS/TLS, CORS com origens reais e rate limiting/WAF de borda;
- backups e restauração periódica de MySQL;
- monitoramento, métricas, logs, alertas e gestão de secrets;
- smoke tests com clientes Android/Web em staging;
- política aprovada de retenção/anonimização e revisão LGPD.

Actuator/health existe; dashboards e monitoramento externo dependem do provedor/ambiente.

## 12. Escopo posterior

Não fazem parte do backend MVP validado: login social, MFA, IA, hidratação/planejamento alimentar, barcode/Open Food Facts, uploads/processamento de mídia e CDN, visualização 3D em tempo real, analytics avançado e sincronização incremental. Esses itens exigem decisão de produto, fornecedor/infraestrutura e testes próprios; não devem ser tratados pelo front-end como endpoints já disponíveis.
