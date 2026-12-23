# VIGORA — Backend

API REST do VIGORA, aplicativo de treinamento físico e acompanhamento nutricional. Backend em monólito modular Java/Spring, com MySQL e migrations Flyway.

> **Estado desta branch:** implementação do MVP ampliada e em revisão na [PR #4](https://github.com/devEduLucas/VIGORA_Backend/pull/4). A PR permanece como rascunho e não foi mesclada. As migrations V1–V15 passaram pela aplicação automatizada em MySQL 8.4; consulte os checks na PR antes do merge.

## Stack

| Tecnologia | Versão / finalidade |
|---|---|
| Java | 21 |
| Spring Boot | 4.2.1 |
| Spring MVC / Security | API REST, autenticação e autorização JWT |
| Spring Data JPA / Hibernate | identidade e entidades |
| Spring JDBC | consultas/transações dos agregados de treino e nutrição |
| Jakarta Bean Validation | validação de entrada |
| MySQL | 8.4 |
| Flyway | migrations V1–V15 |
| JUnit 5 / Mockito | testes |
| Maven Wrapper | build e verificação |
| Spring Boot Actuator | health checks |

## Módulos

- **identity:** cadastro, login, JWT, rotação de refresh token, rate limiting compartilhado para autenticação, permissões, perfil, medidas corporais, objetivos, restrições alimentares, consentimentos, exportação e exclusão da conta.
- **training:** catálogo oficial e particular de exercícios, variações, grupos musculares, equipamentos, fichas, dias, prescrição por série, sessões, snapshots, histórico e sincronização offline idempotente.
- **nutrition:** catálogo oficial TACO e alimentos particulares, nutrientes por base de 100 g/100 ml, porções, conversões explícitas, refeições com snapshots nutricionais, metas e resumo diário.

IA, hidratação, planejamento alimentar, lista de compras, barcode/Open Food Facts, uploads/CDN e visualização 3D continuam fora do MVP, conforme a definição do produto.

## Documentação

- [Visão do produto](docs/PROJECT_OVERVIEW.md)
- [Arquitetura](docs/ARCHITECTURE.md)
- [Identidade e autenticação](docs/IDENTITY.md)
- [Treinamento e sessões](docs/TRAINING.md)
- [Nutrição e cálculos](docs/NUTRITION.md)
- [Operação, deploy e prontidão](docs/OPERATIONS.md)
- [Modelo de dados](docs/DATABASE.md)
- [Baseline e DER](docs/database/README.md)
- [Contribuição](CONTRIBUTING.md)

## Banco e migrations

V1–V8 formam a baseline original. V9 inclui a permissão de exercícios particulares; V10 adiciona o hash de sincronização idempotente; V11 mantém precisão e valores ausentes; V12 importa os 597 alimentos TACO e porções de 100 g; V13 importa 19.694 valores nutricionais da composição e do perfil de ácidos graxos; V14 amplia a atribuição nutricional do snapshot; V15 adiciona buckets compartilhados de rate limiting para autenticação.

Não altere migrations aplicadas em ambientes compartilhados. Qualquer ajuste de schema deve ser uma migration Flyway nova. A CI executa V1–V15 na ordem numérica em MySQL 8.4 e verifica a contagem dos dados oficiais.

## Configuração local

Pré-requisitos: JDK 21, MySQL 8.4, Git. Crie um schema vazio chamado `vigora_db`. A aplicação usa `ddl-auto: validate`; o Flyway controla o schema.

| Variável | Obrigatória | Padrão |
|---|---:|---|
| `DB_URL` | Não | `jdbc:mysql://localhost:3306/vigora_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` |
| `DB_USERNAME` | Não | `root` |
| `DB_PASSWORD` | Não | vazio (somente local) |
| `JWT_SECRET` | **Sim** | sem padrão; Base64 com pelo menos 32 bytes |
| `JWT_ISSUER` | Não | `vigora-backend` |
| `JWT_ACCESS_TOKEN_TTL` | Não | `PT15M` |
| `JWT_REFRESH_TOKEN_TTL` | Não | `P30D` |
| `AUTH_LOGIN_LIMIT_PER_IP` | Não | `60` por 15 min |
| `AUTH_LOGIN_LIMIT_PER_ACCOUNT_IP` | Não | `5` por 15 min |
| `AUTH_REGISTER_LIMIT_PER_IP` | Não | `5` por 1 hora |
| `AUTH_REFRESH_LIMIT_PER_IP` | Não | `30` por 15 min |
| `AUTH_RATE_LIMIT_TRUST_FORWARDED_FOR` | Não | `false` |
| `PORT` | Não | `8080` |

Gere uma chave JWT com `openssl rand -base64 32`. Exemplo Linux/macOS/Git Bash:

```bash
export DB_URL='jdbc:mysql://localhost:3306/vigora_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
export DB_USERNAME='root'
export DB_PASSWORD='sua_senha_local'
export JWT_SECRET="$(openssl rand -base64 32)"
./mvnw clean verify
./mvnw spring-boot:run
```

Windows PowerShell:

```powershell
$env:DB_URL = "jdbc:mysql://localhost:3306/vigora_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
$env:DB_USERNAME = "root"
$env:DB_PASSWORD = "sua_senha_local"
$env:JWT_SECRET = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
.\mvnw.cmd clean verify
.\mvnw.cmd spring-boot:run
```

Nunca versione ou registre o valor de `JWT_SECRET`. Em produção, configure-o no secret manager do provedor.

## Endpoints principais

Todos os endpoints de negócio ficam sob `/api/v1`. Os contratos, exemplos e permissões estão nos documentos de cada módulo.

| Área | Prefixo |
|---|---|
| Cadastro/autenticação | `/auth` |
| Perfil/medidas/objetivos/conta | `/users/me` |
| Exercícios/equipamentos/músculos | `/exercises`, `/equipment`, `/muscle-groups` |
| Fichas e dias | `/workouts`, `/workout-days` |
| Sessões | `/training-sessions` |
| Alimentos | `/nutrition/foods` |
| Refeições | `/nutrition/meals` |
| Metas e resumo | `/nutrition/goals`, `/nutrition/summary/daily` |

Rotas protegidas exigem `Authorization: Bearer <accessToken>`.

## Qualidade / CI

```bash
./mvnw clean verify
```

GitHub Actions executa Maven verify em Java 21/MySQL 8.4 e aplica as migrations V1–V15 em um banco MySQL 8.4 vazio. Os testes unitários cobrem autenticação/permissões, perfil/IMC, hash/idempotência de sessão, cálculo MET e cálculos/conversões nutricionais, incluindo valores ausentes e anomalias da fonte.

A cobertura de integração HTTP e de consultas SQL específicas de domínio ainda precisa ser ampliada antes da produção. Os checks verdes provam compilação, testes existentes e migrations, não substituem teste de aceitação com o cliente Android/Web.

## Fluxo de contribuição

Não desenvolva diretamente na `main`. Crie uma branch por funcionalidade, faça commits pequenos e descritivos, execute testes e abra Pull Request. Não mescle a PR #4 sem revisão funcional, de segurança e de deploy.
