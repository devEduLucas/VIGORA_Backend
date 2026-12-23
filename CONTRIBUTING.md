# Contribuindo para a VIGORA Backend

Este documento define o fluxo de trabalho para manter histórico Git, branches, commits e Pull Requests consistentes.

## 1. Princípios

- Não desenvolver diretamente na main.
- Criar uma branch por tarefa coesa.
- Não misturar módulos ou correções sem relação no mesmo PR.
- Manter commits pequenos, claros e revisáveis.
- Executar build e testes pertinentes antes de abrir PR.
- Não versionar secrets, arquivos locais, dumps de banco ou dados pessoais.
- Usar git add caminho/do/arquivo explicitamente; evitar adicionar indiscriminadamente todo o diretório.

## 2. Branches

Formato:

    <tipo>/<modulo>-<descricao>

Tipos permitidos:

| Tipo | Uso |
|---|---|
| feat/ | Nova funcionalidade |
| fix/ | Correção de defeito |
| refactor/ | Refatoração sem mudança funcional pretendida |
| test/ | Testes |
| docs/ | Documentação |
| chore/ | Manutenção e configuração |
| build/ | Dependências e build |
| ci/ | Integração contínua |
| perf/ | Otimização |

Exemplos:

    docs/project-and-architecture-guides
    chore/backend-project-setup
    feat/identity-user-registration
    feat/identity-jwt-authentication
    feat/training-exercise-catalog
    feat/training-workout-management
    feat/training-session-history
    feat/nutrition-food-catalog
    feat/nutrition-meal-management
    fix/training-session-sync
    test/nutrition-calorie-calculation
    ci/github-actions-backend

Use nomes em inglês, minúsculos e separados por hífen. A branch deve descrever a mudança, não a pessoa que a executa.

## 3. Commits

Adotar Conventional Commits:

    <tipo>(<escopo>): <descricao>

Tipos comuns:

- feat: funcionalidade;
- fix: correção;
- refactor: refatoração;
- test: testes;
- docs: documentação;
- chore: manutenção;
- build: dependências/build;
- ci: pipeline;
- perf: desempenho.

Exemplos:

    chore(backend): initialize Spring Boot project
    docs(project): document product scope and architecture
    feat(identity): implement user registration
    feat(training): add exercise variation catalog
    fix(training): prevent duplicate workout sessions
    refactor(nutrition): isolate food catalog services
    test(identity): cover user data isolation
    build(deps): configure Flyway MySQL module
    ci(backend): add Maven verification workflow

Mensagens devem ser em inglês, objetivas e descrever a intenção. Evitar update, changes, fix bugs e final commit.

## 4. Fluxo de trabalho

    git switch main
    git pull origin main
    git switch -c feat/training-exercise-catalog

    # implementar a tarefa
    git status
    git diff

    # adicionar apenas arquivos relacionados
    git add src/main/java/.../Exercise.java
    git add src/test/java/.../ExerciseTest.java

    git commit -m "feat(training): add exercise catalog"
    git push -u origin feat/training-exercise-catalog

Depois, abrir Pull Request para main. Não fazer push direto na branch principal.

## 5. Pull Requests

Título recomendado:

    feat(training): add exercise variation catalog

Descrição:

    ## Objective
    Explain the purpose of this pull request.

    ## Changes
    - List the relevant implementation changes.
    - Identify the affected modules.
    - Mention database or API contract changes.

    ## Validation
    - [ ] Unit tests executed.
    - [ ] Integration tests executed when applicable.
    - [ ] Maven verification completed.
    - [ ] Database migrations validated when applicable.
    - [ ] No unrelated changes included.

    ## Risks and impacts
    Describe compatibility, migration, security or operational impacts.

    ## Related issues
    Closes #issue-number

Antes do merge:

- revisar o diff completo;
- conferir testes e CI;
- validar migrations quando houver;
- confirmar que não há secrets ou arquivos locais;
- verificar se a mudança respeita os limites entre módulos.

Preferir squash merge para manter a main com histórico linear e mensagens claras, salvo necessidade técnica diferente.

## 6. Definition of Done

Uma tarefa só é considerada concluída quando:

- atende ao escopo do issue/PR;
- respeita os limites do módulo;
- possui validações e tratamento de erros adequados;
- possui testes proporcionais ao risco;
- atualiza documentação quando contratos ou regras mudam;
- não introduz secrets;
- passa pelas verificações obrigatórias do CI;
- é integrada à main por Pull Request aprovado.
