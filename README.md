# VIGORA — Backend

API REST do VIGORA, aplicativo de treinamento físico e acompanhamento nutricional. Backend em monólito modular Java/Spring, com MySQL e migrations Flyway.

> **Escopo implementado:** identidade e ciclo de vida da conta; catálogo oficial e particular; manutenção de fichas e prescrições; sessões offline idempotentes com snapshots; catálogo TACO, refeições e metas nutricionais. A prontidão para produção ainda depende de verificação de e-mail, configuração SMTP/CORS/TLS, validação com clientes e configuração operacional no provedor.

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
| JUnit 5 / Mockito | testes unitários e de integração |
| Maven Wrapper | build e verificação |
| Spring Boot Actuator | health checks |

## Módulos

- **identity:** cadastro, login, JWT, rotação de refresh token, rate limiting compartilhado, recuperação de senha por token de uso único via SMTP, permissões, perfil, medidas corporais, objetivos, restrições alimentares, consentimentos, exportação e exclusão da conta.
- **training:** catálogo oficial e particular de exercícios, CRUD de exercícios/variações particulares com soft delete, edição/reordenação de dias e exercícios planejados, prescrição por série, sessões e snapshots históricos imutáveis, histórico e sincronização offline idempotente.
- **nutrition:** catálogo oficial TACO e alimentos particulares com CRUD e soft delete, nutrientes por base de 100 g/100 ml, porções, conversões explícitas, refeições com edição e snapshots nutricionais atômicos, metas com edição/encerramento e resumo diário.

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
- [Estratégia de testes](docs/TESTING.md)
- [Contribuição](CONTRIBUTING.md)

## Executar com Docker

Com Docker Desktop instalado, o Compose sobe MySQL 8.4 e a API Java 21. O volume preserva os dados; no primeiro início, Flyway aplica V1–V15. Não é necessário instalar Java, Maven ou MySQL no Windows para executar esta configuração.

1. Copie o arquivo de exemplo: CMD: copy .env.example .env (PowerShell: Copy-Item .env.example .env).
2. Edite .env e substitua as senhas de exemplo. Gere uma chave JWT no PowerShell com:

    $bytes = New-Object byte[] 32
    $rng = [Security.Cryptography.RandomNumberGenerator]::Create()
    $rng.GetBytes($bytes)
    [Convert]::ToBase64String($bytes)

3. Copie o resultado para JWT_SECRET e execute:

    docker compose up --build -d

4. Acompanhe a API e as migrations:

    docker compose logs -f api

API: http://localhost:8080  
Health check: http://localhost:8080/actuator/health

Para parar sem apagar o banco: docker compose down. Os dados ficam no volume vigora_mysql_data. Não use docker compose down -v, exceto quando quiser apagar o banco local. O arquivo .env contém segredos e não deve ser enviado ao Git.

## Banco e migrations

V1–V8 formam a baseline original. V9 inclui a permissão de exercícios particulares; V10 adiciona o hash de sincronização idempotente; V11 mantém precisão e valores ausentes; V12 importa os 597 alimentos TACO e porções de 100 g; V13 importa 19.694 valores nutricionais da composição e do perfil de ácidos graxos; V14 amplia a atribuição nutricional do snapshot; V15 adiciona buckets compartilhados de rate limiting para autenticação. A tabela de tokens de recuperação já existe desde V1 e é reutilizada sem alterar migrations aplicadas.

Não altere migrations aplicadas em ambientes compartilhados. Qualquer ajuste de schema deve ser uma migration Flyway nova. A CI executa V1–V15 na ordem numérica em MySQL 8.4 e verifica contagem e integridade dos dados oficiais.

## Configuração local

Pré-requisitos: JDK 21, MySQL 8.4, Git. Crie um schema vazio chamado `vigora_db`. A aplicação usa `ddl-auto: validate`; o Flyway controla o schema.

| Variável | Obrigatória | Padrão |
|---|---:|---|
| `DB_URL` | Não | JDBC local para `vigora_db` |
| `DB_USERNAME` | Não | `root` |
| `DB_PASSWORD` | Não | vazio (somente local) |
| `JWT_SECRET` | **Sim** | sem padrão; Base64 com pelo menos 32 bytes |
| `JWT_ISSUER` | Não | `vigora-backend` |
| `JWT_ACCESS_TOKEN_TTL` | Não | `PT15M` |
| `JWT_REFRESH_TOKEN_TTL` | Não | `P30D` |
| `CORS_ALLOWED_ORIGINS` | Não | vazio; origens exatas separadas por vírgula |
| `MAIL_HOST` | Para recuperação | sem padrão |
| `MAIL_PORT` | Não | `587` |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | Conforme SMTP | sem padrão |
| `PASSWORD_RESET_MAIL_FROM` | Para recuperação | sem padrão |
| `PASSWORD_RESET_URL` | Para recuperação | URL HTTPS do cliente |
| `PASSWORD_RESET_TOKEN_TTL` | Não | `PT30M` |
| `AUTH_LOGIN_LIMIT_PER_IP` | Não | `60` por 15 min |
| `AUTH_LOGIN_LIMIT_PER_ACCOUNT_IP` | Não | `5` por 15 min |
| `AUTH_REGISTER_LIMIT_PER_IP` | Não | `5` por 1 hora |
| `AUTH_REFRESH_LIMIT_PER_IP` | Não | `30` por 15 min |
| `AUTH_RATE_LIMIT_TRUST_FORWARDED_FOR` | Não | `false` |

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
.mvnw.cmd clean verify
.mvnw.cmd spring-boot:run
```

Nunca versione ou registre o valor de `JWT_SECRET` ou das credenciais SMTP. Em produção, configure-os no secret manager do provedor. Defina `CORS_ALLOWED_ORIGINS` com as origens exatas do cliente web, separadas por vírgula; curingas não são aceitos e o padrão vazio bloqueia CORS cross-origin. Sem SMTP/remetente/URL configurados, o endpoint de solicitação retorna HTTP 503 sem consultar se o e-mail existe.

## Endpoints principais

Todos os endpoints de negócio ficam sob `/api/v1`. Os contratos, exemplos e permissões estão nos documentos de cada módulo.

| Área | Prefixo |
|---|---|
| Cadastro/autenticação/recuperação | `/auth` |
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

GitHub Actions executa Maven verify em Java 21/MySQL 8.4 e aplica as migrations V1–V15 em um banco MySQL 8.4 vazio. A suíte combina testes unitários de regras/serviços, integração com MySQL para persistência, ownership e preservação de snapshots, e testes HTTP com MockMvc para autenticação, Problem Details, autorização, CORS, CRUD de catálogos, manutenção de fichas, edição de refeições/metas e fluxos de autenticação com JWT real. Checks verdes não substituem testes de aceitação com Android/Web nem configuração de produção.

## Fluxo de contribuição

Não desenvolva diretamente na `main`. Crie uma branch por funcionalidade, faça commits pequenos e descritivos, execute testes e abra Pull Request. A integração deve ocorrer somente após revisão funcional, de segurança e de deploy.
