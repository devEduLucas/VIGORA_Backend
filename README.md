# VIGORA — Backend

API REST do VIGORA, aplicativo Android de treinamento físico e acompanhamento nutricional. O backend é um monólito modular em Java/Spring Boot, com MySQL e Flyway.

> **Situação desta branch:** módulos de identidade, treinamento e nutrição implementados em escopo MVP, em revisão na [PR #4](https://github.com/devEduLucas/VIGORA_Backend/pull/4). A PR permanece em rascunho e não foi mesclada. O catálogo oficial de alimentos ainda depende da importação dos 597 registros da TACO; não há valores nutricionais fictícios no banco.

## Stack

| Tecnologia | Versão / finalidade |
|---|---|
| Java | 21 |
| Spring Boot | 4.2.1 |
| Spring MVC | API REST |
| Spring Security | JWT, autenticação e autorização |
| Spring Data JPA / Hibernate | Identidade e persistência |
| Spring JDBC | Consultas e escrita dos agregados de treino/nutrição |
| Jakarta Bean Validation | Validação de entrada |
| MySQL | 8.4 LTS |
| Flyway | Migrations V1–V10 |
| Maven Wrapper | Build |
| JUnit 5 / Mockito | Testes unitários |
| Spring Boot Actuator | Health check |

## Módulos

- **identity:** cadastro, login, JWT, refresh-token rotation, permissões, perfil, medidas corporais, objetivos, restrições alimentares, consentimentos, exportação e exclusão da conta.
- **training:** catálogo de exercícios oficiais e particulares, variações, equipamentos, grupos musculares, fichas, dias, exercícios prescritos, sessões, histórico, snapshots e sincronização idempotente.
- **nutrition:** alimentos globais/particulares, nutrientes, porções, conversões explícitas, refeições com snapshots nutricionais, metas e resumo diário.

A IA, hidratação, planejamento de refeições, lista de compras, barcode/Open Food Facts, mídia externa e visualização 3D permanecem fora deste MVP, conforme o escopo de produto.

## Documentação

- [Visão do produto](docs/PROJECT_OVERVIEW.md)
- [Arquitetura](docs/ARCHITECTURE.md)
- [Identidade e autenticação](docs/IDENTITY.md)
- [Treinamento e sessões](docs/TRAINING.md)
- [Nutrição e cálculos](docs/NUTRITION.md)
- [Operação e deploy](docs/OPERATIONS.md)
- [Modelo de dados](docs/DATABASE.md)
- [Baseline e DER](docs/database/README.md)
- [Contribuição](CONTRIBUTING.md)

## Migrations

- V1–V8: baseline relacional e catálogo inicial, incluindo identidade e permissões.
- V9: permissão `EXERCISE_WRITE_SELF` para criação de exercícios particulares por usuários.
- V10: hash SHA-256 do payload de sincronização de sessão, usado para detectar reenvios idempotentes.

As migrations V1–V10 são aplicadas em ordem numérica e validadas em MySQL 8.4 no GitHub Actions. Não edite migrations já aplicadas em ambientes compartilhados; crie uma nova versão Flyway.

## Pré-requisitos

- JDK 21.
- MySQL 8.4.
- Git.
- Docker é recomendado para executar MySQL local e reproduzir a CI.

Crie um banco vazio chamado `vigora_db` e configure as variáveis abaixo. Gere uma chave forte para JWT com `openssl rand -base64 32`; use o resultado como valor de `JWT_SECRET`.

| Variável | Obrigatória | Padrão |
|---|---:|---|
| `DB_URL` | Não | `jdbc:mysql://localhost:3306/vigora_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC` |
| `DB_USERNAME` | Não | `root` |
| `DB_PASSWORD` | Não | vazio (somente desenvolvimento local) |
| `JWT_SECRET` | **Sim** | Sem padrão; Base64 com pelo menos 32 bytes |
| `JWT_ISSUER` | Não | `vigora-backend` |
| `JWT_ACCESS_TOKEN_TTL` | Não | `PT15M` |
| `JWT_REFRESH_TOKEN_TTL` | Não | `P30D` |
| `PORT` | Não | `8080` |

Exemplo Linux/macOS/Git Bash:

    export DB_URL='jdbc:mysql://localhost:3306/vigora_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC'
    export DB_USERNAME='root'
    export DB_PASSWORD='sua_senha_local'
    export JWT_SECRET="$(openssl rand -base64 32)"
    ./mvnw clean verify
    ./mvnw spring-boot:run

Windows PowerShell:

    $env:DB_URL = "jdbc:mysql://localhost:3306/vigora_db?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
    $env:DB_USERNAME = "root"
    $env:DB_PASSWORD = "sua_senha_local"
    $env:JWT_SECRET = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
    .\mvnw.cmd clean verify
    .\mvnw.cmd spring-boot:run

O Flyway aplica as migrations na inicialização. O Hibernate usa `ddl-auto: validate`; não altera o schema automaticamente.

## Endpoints principais

Todos os endpoints de negócio ficam sob `/api/v1`. Os contratos completos, permissões e exemplos estão nos documentos de cada módulo.

| Área | Prefixo |
|---|---|
| Cadastro/autenticação | `/auth` |
| Usuário/perfil/medidas/objetivos | `/users/me` |
| Exercícios/equipamentos/músculos | `/exercises`, `/equipment`, `/muscle-groups` |
| Fichas e dias | `/workouts`, `/workout-days` |
| Sessões e histórico | `/training-sessions` |
| Alimentos | `/nutrition/foods` |
| Refeições | `/nutrition/meals` |
| Metas e resumo diário | `/nutrition/goals`, `/nutrition/summary/daily` |

Rotas protegidas exigem `Authorization: Bearer <accessToken>`. O cadastro cria a role `USER); as permissões são incluídas no JWT.

## Qualidade e CI

Executar localmente:

    ./mvnw clean verify

Os workflows do GitHub Actions validam:
- build e testes Maven com Java 21 e MySQL 8.4;
- aplicação de todas as migrations num banco vazio MySQL 8.4;
- catálogo, constraints e regras de unicidade;
- ordem transacional da exclusão de conta.

Os testes unitários cobrem atualmente regras de autenticação/permissões, estimativa MET, hash/idempotência, cálculo nutricional, conversão por densidade/porções e IMC. Os fluxos HTTP e os repositórios de domínio ainda precisam de cobertura de integração mais ampla antes da produção.

## Regras de contribuição

Não desenvolver diretamente na `main). Abra uma branch específica, use commits pequenos e descritivos, execute os testes e abra uma Pull Request. Não mescle a PR de MVP sem revisão funcional e operacional.
