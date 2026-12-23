# Estratégia de testes do VIGORA Backend

## Camadas cobertas

A suíte é organizada em três níveis complementares:

1. **Unitários:** testam regras de serviço e cálculos sem depender de MySQL. Exemplos: limites de repetições, unicidade da ordem das prescrições, intervalos de metas, sobreposição de vigência, validação de propriedade e cálculos nutricionais.
2. **Integração com MySQL:** usam Spring Boot e MySQL 8.4 real para validar SQL, transações, índices únicos, FKs, locks, migrations, ownership, idempotência de PUT, concorrência e preservação do histórico. Também verificam que a reordenação sem alteração e a repetição de atualizações iguais não mudam a versão da ficha nem recriam IDs de prescrições. Esses testes não devem ser substituídos por H2, pois o backend depende de UUID binário, UUID_TO_BIN, JSON e semântica MySQL.
3. **HTTP/E2E de aplicação:** usam MockMvc através da cadeia real do Spring MVC/Security, com cadastro de usuários, JWT assinado, permissões e chamadas encadeadas dos endpoints. Cobrem 401/403, CORS, validação, ownership entre dois usuários, cadastro/verificação de e-mail/login/refresh/replay, reenvio e replay de token de verificação, rate limiting, CRUD privado, manutenção de fichas, edição de refeições e metas, exclusão de conta e tentativa de reutilizar access token ainda válido após a exclusão.

## Executar localmente

Pré-requisitos: JDK 21 e MySQL 8.4. Configure um banco descartável vazio e as variáveis DB_URL, DB_USERNAME, DB_PASSWORD e JWT_SECRET (a chave de teste do perfil test é separada da configuração de produção).

```bash
./mvnw --batch-mode clean verify
```

Windows PowerShell:

```powershell
.\mvnw.cmd --batch-mode clean verify
```

Não execute a suíte contra um banco com dados reais: os testes de integração criam e alteram registros. Use sempre um schema dedicado de desenvolvimento/testes.

## GitHub Actions

O workflow **Backend CI** executa clean verify em Java 21 com um serviço MySQL 8.4 descartável.

O workflow **Database migrations** cria um banco vazio, aplica todas as migrations versionadas em ordem e verifica:
- contagem e integridade do catálogo oficial TACO;
- permissões e papéis;
- constraints de unicidade;
- exclusividade de sessão ativa;
- presença das estruturas necessárias para recuperação de senha, verificação de e-mail e rate limiting;
- tabela de tokens de verificação, índice único do hash e execução da migration V16;
- ordem de exclusão compatível com as FKs.

Uma execução verde comprova o código e o schema testados no commit, mas não substitui smoke tests com os clientes Android/Web em staging nem valida configuração externa de SMTP, CORS, TLS, backups, alertas ou restauração.

## Boas práticas ao acrescentar testes

- Inclua testes unitários para cada regra nova de serviço.
- Inclua integração MySQL para qualquer consulta SQL/alteração transacional e para condições de concorrência/ownership.
- Inclua pelo menos um teste HTTP autenticado e um teste negativo (usuário sem permissão ou proprietário incorreto) para cada novo grupo de endpoints.
- Para dados históricos, confirme tanto o estado atual quanto os snapshots antigos após editar/excluir logicamente a origem.
- Para autenticação, prove o bloqueio de login/refresh antes da confirmação, consumo único, expiração, reenvio que invalida o link anterior e ausência de tokens brutos no banco.
- Para operações concorrentes, execute em transações separadas a disputa por sessão ativa e por períodos de metas; somente uma operação incompatível pode confirmar.
- Para exportação/exclusão de conta, valide dados dependentes em múltiplos módulos, a manutenção do registro operacional de exclusão e a ausência de hashes/senhas/tokens no export.
- Após excluir uma conta, reutilize um access JWT ainda dentro do TTL e confirme que leitura e escrita de perfil retornam 404 sem inserir dados órfãos. Escritas de perfil devem bloquear a linha do usuário ativo antes de gravar, para serializar com a exclusão.
- Para PUT idempotente, repita o mesmo payload e a mesma ordenação completa; confirme que a versão permanece estável e que as identidades das prescrições, itens de refeição e porções de alimento existentes não são substituídas.
- Não use mocks para tentar provar constraints, locks, isolamento entre usuários ou semântica de MySQL.
- Não deixe dados de teste ou credenciais reais versionados; as fixtures devem ser sintéticas.