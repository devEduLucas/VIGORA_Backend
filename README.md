# VIGORA Backend

<div align="center">
  <img src="https://raw.githubusercontent.com/devEduLucas/VIGORA_Mobile/main/assets/vigora-logo.svg" alt="VIGORA — Fitness, nutrição, evolução e treino" width="420" />
  <h3>A base que conecta treino, nutrição e evolução.</h3>
  <p>API REST e regras de negócio da plataforma VIGORA, desenvolvidas em Java e Spring Boot.</p>
  <p>
    <a href="https://github.com/devEduLucas/VIGORA_Backend/actions/workflows/backend-ci.yml"><img src="https://img.shields.io/github/actions/workflow/status/devEduLucas/VIGORA_Backend/backend-ci.yml?branch=main&label=Backend%20CI&logo=githubactions" alt="Backend CI"></a>
    <img src="https://img.shields.io/badge/Java-21-ED8B00?logo=openjdk" alt="Java 21">
    <img src="https://img.shields.io/badge/Spring%20Boot-4.2.1-6DB33F?logo=springboot" alt="Spring Boot 4.2.1">
    <img src="https://img.shields.io/badge/MySQL-8.4-4479A1?logo=mysql" alt="MySQL 8.4">
    <img src="https://img.shields.io/badge/Flyway-Database%20Migrations-CC0200?logo=flyway" alt="Flyway">
    <img src="https://img.shields.io/badge/Build-Maven-C71A36?logo=apachemaven" alt="Maven">
  </p>
</div>

---

## Sobre o projeto

O **VIGORA Backend** é responsável por autenticação, autorização, persistência e regras de negócio utilizadas pelo aplicativo VIGORA. A API centraliza os domínios de identidade, treinamento e nutrição em um **monólito modular**, preparado para evoluir sem fragmentar prematuramente o sistema em microsserviços.

O backend mantém os dados nutricionais e os históricos como fonte de verdade. Integrações externas, incluindo IA, auxiliam a experiência do usuário, mas não substituem as regras e validações do domínio.

## Arquitetura

```mermaid
flowchart TD
    APP["VIGORA Mobile<br/>React Native + Expo"] --> API["REST API<br/>Spring Boot · /api/v1"]

    API --> ID["Identity<br/>Conta · JWT · Perfil"]
    API --> TR["Training<br/>Exercícios · Fichas · Sessões"]
    API --> NU["Nutrition<br/>Alimentos · Refeições · Metas"]

    ID --> DB[("MySQL 8.4")]
    TR --> DB
    NU --> DB

    NU --> AI["Nutrition AI"]
    AI --> GEM["Google Gemini<br/>Interpretação da descrição"]
    AI --> TACO["Catálogo TACO"]
    AI --> USDA["USDA FoodData Central"]
```

## Módulos e funcionalidades

### Identity

- Cadastro, login e autenticação com JWT.
- Access tokens de curta duração e refresh tokens com rotação.
- Recuperação de senha e confirmação de e-mail por tokens de uso único e integração transacional via API Brevo (HTTPS).
- Autorização por permissões e isolamento dos dados por proprietário.
- Perfil, medidas corporais, objetivos, restrições e consentimentos.
- Exportação e exclusão da conta.
- Rate limiting compartilhado para proteger operações de autenticação.

### Training

- Catálogo oficial de exercícios, variações, equipamentos e grupos musculares.
- Exercícios e variações particulares por usuário, com soft delete.
- Criação e manutenção de fichas, dias, ordenação e prescrições por série.
- Sessões de treino, histórico e snapshots para preservar os dados registrados.
- Sincronização idempotente de sessões, preparada para o uso mobile.

### Nutrition

- Catálogo nutricional TACO e alimentos particulares.
- Nutrientes, porções e conversões explícitas de quantidade.
- Registro e edição de refeições com snapshots nutricionais.
- Metas nutricionais com períodos de vigência.
- Resumo nutricional diário e cálculo dos totais a partir das fontes cadastradas.

### Nutrition AI

A API oferece um fluxo assistido para registrar refeições a partir de linguagem natural:

1. O aplicativo envia uma descrição para `POST /api/v1/nutrition/ai/analyze`.
2. O Gemini identifica alimentos, preparações e quantidades descritas.
3. O backend procura correspondências primeiro no catálogo local TACO.
4. Quando não encontra correspondência local, pode consultar o USDA FoodData Central.
5. A API retorna opções, origem dos dados, nutrientes disponíveis e quantidades que precisam de confirmação.
6. O usuário revisa as opções e confirma as quantidades.
7. `POST /api/v1/nutrition/ai/meals` registra a refeição usando o fluxo nutricional existente.

**A IA não calcula nem inventa macros.** Os valores nutricionais vêm das fontes catalogadas, e quantidades estimadas ou ausentes precisam ser confirmadas pelo usuário antes do registro. As credenciais Gemini e USDA ficam exclusivamente no ambiente do backend.

## Stack tecnológica

| Tecnologia | Responsabilidade |
|---|---|
| **Java 21** | Linguagem da aplicação. |
| **Spring Boot 4.2.1** | Configuração e execução do serviço. |
| **Spring MVC** | Endpoints REST. |
| **Spring Security + OAuth2 Resource Server / JOSE** | Autenticação JWT e autorização. |
| **Spring Data JPA / Hibernate** | Persistência e validação do modelo. |
| **Spring JDBC** | Consultas e operações transacionais específicas. |
| **Jakarta Bean Validation** | Validação dos contratos de entrada. |
| **MySQL 8.4** | Banco de dados relacional. |
| **Flyway** | Versionamento e evolução do schema. |
| **Maven Wrapper** | Build reproduzível. |
| **JUnit 5 / Mockito / Spring Boot Test** | Testes unitários e de integração. |
| **Spring Boot Actuator** | Health checks e observabilidade básica. |
| **Docker Compose** | Ambiente local com API e MySQL. |
| **GitHub Actions** | Build, testes e validação das migrations. |

## Estrutura do projeto

```text
src/main/java/com/fitness/fitness_api/
├── identity/
│   ├── controller/
│   ├── domain/
│   ├── dto/
│   ├── repository/
│   ├── security/
│   └── service/
├── training/
│   ├── controller/
│   ├── dto/
│   ├── repository/
│   └── service/
├── nutrition/
│   ├── config/
│   ├── controller/
│   ├── dto/
│   ├── repository/
│   └── service/
└── shared/
    └── api/

src/main/resources/
├── application.yaml
└── db/migration/           # Migrations Flyway V1–V17

src/test/java/               # Testes unitários e de integração
docs/                        # Arquitetura, domínios e operação
```

## Executando localmente com Docker

A maneira mais simples de iniciar a API é utilizar o Docker Compose. Ele sobe o MySQL 8.4 e o serviço Java; o Flyway aplica as migrations no primeiro início.

### Requisitos

- Docker Desktop com Docker Compose.
- Git.

### 1. Configurar variáveis de ambiente

Copie o arquivo de exemplo:

```bash
cp .env.example .env
```

No Windows PowerShell:

```powershell
Copy-Item .env.example .env
```

Edite `.env` e substitua as senhas de exemplo. Gere um segredo JWT aleatório com pelo menos 32 bytes:

```bash
openssl rand -base64 32
```

Copie o resultado para `JWT_SECRET`. Não utilize a chave de exemplo em nenhum ambiente compartilhado ou publicado.

### 2. Iniciar os serviços

```bash
docker compose up --build -d
```

### 3. Acompanhar a inicialização

```bash
docker compose logs -f api
```

Quando a API estiver pronta:

- **API:** [http://localhost:8080](http://localhost:8080)
- **Health check:** [http://localhost:8080/actuator/health](http://localhost:8080/actuator/health)

Para parar os serviços sem apagar os dados:

```bash
docker compose down
```

Os dados do MySQL ficam no volume `vigora_mysql_data`. O comando `docker compose down -v` também remove esse volume e apaga o banco local.

## Configurações principais

| Variável | Descrição |
|---|---|
| `DB_URL` | JDBC URL de conexão MySQL. |
| `DB_USERNAME` / `DB_PASSWORD` | Credenciais do usuário da aplicação. |
| `JWT_SECRET` | Segredo Base64 obrigatório, com no mínimo 32 bytes. |
| `JWT_ISSUER` | Emissor validado nos tokens. |
| `JWT_ACCESS_TOKEN_TTL` | Validade do access token (padrão: 15 minutos). |
| `JWT_REFRESH_TOKEN_TTL` | Validade do refresh token (padrão: 30 dias). |
| `CORS_ALLOWED_ORIGINS` | Origens exatas permitidas para clientes web. |
| `BREVO_API_KEY` / `BREVO_SENDER_NAME` | API transacional Brevo via HTTPS e nome exibido do remetente. |
| `PASSWORD_RESET_MAIL_FROM` / `PASSWORD_RESET_URL` | Remetente verificado e deep link do fluxo de redefinição (ex.: `vigora://reset-password`). |\n| `EMAIL_VERIFICATION_MAIL_FROM` / `EMAIL_VERIFICATION_URL` | Remetente verificado e deep link de confirmação (ex.: `vigora://verify-email`). |\n| `EMAIL_VERIFICATION_TOKEN_TTL` / `PASSWORD_RESET_TOKEN_TTL` | Validade dos tokens de confirmação e redefinição (padrão: 30 minutos). |
| `GEMINI_API_KEY` | Chave da integração Gemini para interpretação de refeições. |
| `GEMINI_MODEL` | Modelo Gemini configurável (padrão definido pela aplicação: `gemini-3.8-flash`). |
| `USDA_FDC_API_KEY` | Chave opcional para consulta complementar ao USDA FoodData Central. |
| `NUTRITION_AI_MAX_ANALYSES_PER_USER_PER_HOUR` | Limite de análises de IA por usuário (padrão: 20). |
| `PORT` / `API_PORT` | Porta HTTP interna e porta publicada pelo Docker Compose. |

As chaves externas devem ser configuradas nos secrets do ambiente de execução, como o Render. Nunca coloque credenciais no aplicativo mobile, em commits ou em arquivos versionados.

## API

Os endpoints de negócio utilizam o prefixo `/api/v1`.

| Domínio | Prefixos |
|---|---|
| Autenticação, recuperação e confirmação de e-mail | `/auth` |
| Perfil e conta | `/users/me` |
| Exercícios e catálogo | `/exercises`, `/equipment`, `/muscle-groups` |
| Fichas e dias de treino | `/workouts`, `/workout-days` |
| Sessões de treino | `/training-sessions` |
| Alimentos | `/nutrition/foods` |
| Refeições | `/nutrition/meals` |
| Metas e resumo diário | `/nutrition/goals`, `/nutrition/summary/daily` |
| Análise de refeição com IA | `/nutrition/ai/analyze`, `/nutrition/ai/meals` |

Rotas protegidas exigem `Authorization: Bearer <accessToken>`. As permissões e os contratos completos estão na documentação de cada módulo.

## Banco de dados e migrations

- Banco de referência: **MySQL 8.4**.
- Evolução do schema controlada exclusivamente pelo **Flyway**.
- Migrations presentes no `main`: **V1 até V17**.
- Hibernate utiliza `ddl-auto=validate`; não atualiza o schema automaticamente.
- Migrations já aplicadas em ambientes compartilhados não devem ser editadas. Novas alterações devem entrar em uma migration versionada.

O workflow [Database migrations](.github/workflows/database-migrations.yml) aplica os arquivos SQL em um MySQL 8.4 limpo e verifica estrutura e integridade do catálogo inicial.

## Testes e CI

Execute build e testes localmente:

```bash
./mvnw clean verify
```

No Windows:

```powershell
.mvnw.cmd clean verify
```

Os workflows do GitHub Actions cobrem:

- Build e testes Maven com Java 21 e MySQL 8.4.
- Validação da configuração Docker Compose.
- Build da imagem Docker do backend.
- Aplicação das migrations e verificações do banco em uma instância MySQL limpa.

## Documentação técnica

- [Visão geral do produto](docs/PROJECT_OVERVIEW.md)
- [Arquitetura](docs/ARCHITECTURE.md)
- [Identidade e autenticação](docs/IDENTITY.md)
- [Treinamento e sessões](docs/TRAINING.md)
- [Nutrição e cálculos](docs/NUTRITION.md)
- [Nutrição com IA](docs/NUTRITION_AI.md)
- [Banco de dados](docs/DATABASE.md)
- [Operação e deploy](docs/OPERATIONS.md)
- [Estratégia de testes](docs/TESTING.md)
- [Contribuição](CONTRIBUTING.md)

## Estado operacional

As funcionalidades documentadas refletem o código deste repositório, mas isso não significa que toda configuração de produção esteja concluída. Antes de disponibilizar o serviço publicamente, configure e valide TLS, CORS com origens oficiais, API Brevo e remetente verificado, secrets, monitoramento, backups, restauração, política de retenção e os fluxos de verificação de e-mail e privacidade descritos em [Operação e deploy](docs/OPERATIONS.md).

## Repositório relacionado

- **Aplicativo mobile:** [devEduLucas/VIGORA_Mobile](https://github.com/devEduLucas/VIGORA_Mobile)

---

<div align="center">
  <sub>VIGORA Backend — Java · Spring Boot · MySQL</sub>
</div>
