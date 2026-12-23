# VIGORA — Backend

API da plataforma VIGORA, um aplicativo Android de treinamento físico e acompanhamento nutricional. O backend centraliza identidade, autenticação, catálogo de exercícios, fichas, sessões de treino, registros alimentares e futuras integrações com inteligência artificial.

> **Status atual:** scaffold inicial do Spring Boot mais baseline relacional em revisão. Esta branch adiciona as migrations V1–V7, com 35 tabelas e seeds iniciais. As funcionalidades descritas nesta documentação representam o escopo planejado; módulos Java de domínio, entidades JPA, repositories e controllers de negócio ainda não foram implementados.

## Stack

| Tecnologia | Versão / finalidade |
|---|---|
| Java | 21 |
| Spring Boot | 4.2.1 |
| Maven | Maven Wrapper |
| Spring MVC | API REST |
| Spring Data JPA / Hibernate | Persistência relacional |
| Spring Security | Autenticação e autorização |
| Bean Validation | Validação de entradas |
| Flyway | Versionamento do schema |
| MySQL | 8.4 LTS — versão-alvo |
| Lombok | Redução de código repetitivo |
| Spring Boot Actuator | Health checks e observabilidade |
| JUnit / Testcontainers | Testes planejados |

O projeto usa o starter MVC do Spring Boot 4 (spring-boot-starter-webmvc) e o módulo flyway-mysql.

**Banco recomendado:** MySQL 8.4 LTS. O MySQL 8.0 chegou ao fim de vida em abril de 2026. Consulte as [notas oficiais do MySQL 8.0](https://dev.mysql.com/doc/relnotes/mysql/8.0/en/) e o [aviso de ciclo de vida da Oracle](https://www.mysql.com/support/eol-notice.html).

## Objetivos do produto

A VIGORA reúne dois domínios independentes:

- **Treinamento:** catálogo de exercícios e variações, fichas personalizadas, séries, cargas, sessões, histórico e evolução.
- **Nutrição:** catálogo de alimentos, porções, refeições, calorias, macronutrientes, metas e histórico alimentar.

O aplicativo cliente será desenvolvido separadamente com React Native, Expo e TypeScript. A primeira plataforma será Android.

## Documentação

- [Visão do produto e escopo funcional](docs/PROJECT_OVERVIEW.md)
- [Arquitetura e contratos da API](docs/ARCHITECTURE.md)
- [Modelo de dados e checklist do banco](docs/DATABASE.md)
- [Baseline SQL e diagrama DBML](docs/database/README.md)
- [Diagrama DBML](docs/database/fitness-api-erd.dbml)
- [Padrões de contribuição](CONTRIBUTING.md)
- [Módulo de identidade, autenticação e permissões](docs/IDENTITY.md)

## Estado atual do repositório

O repositório contém o projeto inicial gerado pelo Spring Initializr: classe de inicialização, configuração mínima em src/main/resources/application.yaml, dependências em pom.xml, Maven Wrapper e teste inicial de carregamento do contexto.

**Baseline SQL:** esta branch adiciona V1–V7 em src/main/resources/db/migration, com 35 tabelas e catálogo inicial de 20 exercícios, 38 variações, 16 grupos musculares e 27 equipamentos. O workflow database-migrations.yml executa as migrations em MySQL 8.4 e verifica constraints e seeds; a execução real no GitHub Actions ainda precisa ser confirmada antes de considerar o baseline aprovado.

**Identidade:** a implementação inicial do módulo identity está nesta entrega: usuários, papéis, permissões, cadastro, autenticação stateless e rotação de refresh tokens. Os módulos training e nutrition continuam planejados e ainda não possuem regras de negócio implementadas.

A estrutura Java gerada atualmente usa o pacote com.fitness.fitness_api. A organização modular descrita na documentação é o destino arquitetural planejado; a migração do pacote deve ocorrer em uma alteração própria e testada.

## Pré-requisitos

- JDK 21.
- Git.
- MySQL 8.4 LTS para desenvolvimento integrado ao banco.
- Docker, recomendado para testes de integração com Testcontainers.

## Executar o scaffold

Linux / macOS / Git Bash:

    ./mvnw clean verify
    ./mvnw spring-boot:run

Windows:

    mvnw.cmd clean verify
    mvnw.cmd spring-boot:run

Neste estágio, a configuração da aplicação contém apenas o nome do serviço. A conexão com MySQL, as variáveis de ambiente e as migrations serão adicionadas após a aprovação do schema.

## Diretrizes arquiteturais

1. Começar pelo backend e validar cada módulo antes da integração mobile correspondente.
2. Manter um **monólito modular**, sem dividir o sistema em microsserviços prematuramente.
3. Separar os módulos identity, training, nutrition, ai e shared.
4. Fazer os módulos conversarem por interfaces e contratos explícitos; não acessar repositórios internos de outro módulo.
5. Versionar toda alteração do banco com Flyway.
6. Preservar snapshots para que alterações futuras em fichas e alimentos não reescrevam históricos.
7. Usar UUIDs para suportar sincronização idempotente do aplicativo offline.
8. Proteger dados pessoais e nutricionais e oferecer mecanismos de exportação e exclusão de conta.

## Fluxo de contribuição

Não desenvolver diretamente na main. Criar uma branch curta e específica, implementar uma mudança coesa, executar os testes e abrir Pull Request.

Consulte [CONTRIBUTING.md](CONTRIBUTING.md) para os padrões de branches, commits e PRs.
