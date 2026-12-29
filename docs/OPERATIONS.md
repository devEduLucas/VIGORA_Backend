# Operação, configuração e prontidão de produção

## Configuração local e produção

A aplicação lê:

| Variável | Finalidade |
|---|---|
| `DB_URL` | JDBC URL MySQL |
| `DB_USERNAME` | Usuário de banco |
| `DB_PASSWORD` | Senha de banco |
| `JWT_SECRET` | Segredo Base64 de pelo menos 32 bytes; obrigatório |
| `JWT_ISSUER` | Emissor validado no JWT |
| `JWT_ACCESS_TOKEN_TTL` | Duração do access token (padrão 15 min) |
| `JWT_REFRESH_TOKEN_TTL` | Duração do refresh token (padrão 30 dias) |
| `CORS_ALLOWED_ORIGINS` | Origens exatas separadas por vírgula; vazio bloqueia acesso CORS de browser |
| `BREVO_API_KEY` | Chave da API transacional Brevo; obrigatória para envio de e-mails |
| `BREVO_SENDER_NAME` | Nome exibido do remetente (padrão `VIGORA`) |
| `PASSWORD_RESET_MAIL_FROM` | E-mail remetente verificado para recuperação de senha |
| `PASSWORD_RESET_URL` | URL HTTPS da tela de redefinição no cliente |
| `PASSWORD_RESET_TOKEN_TTL` | Expiração do token (padrão 30 min; máximo 2 h) |
| `EMAIL_VERIFICATION_MAIL_FROM` | E-mail remetente verificado para confirmação (opcional; usa PASSWORD_RESET_MAIL_FROM como fallback) |
| `EMAIL_VERIFICATION_URL` | Deep link ou URL de confirmação |
| `EMAIL_VERIFICATION_TOKEN_TTL` | Expiração do token de confirmação (padrão 30 min; máximo 2 h) |
| `GOOGLE_OAUTH_CLIENT_IDS` | OAuth Client IDs permitidos, separados por vírgula |
| `AUTH_LOGIN_RATE_WINDOW` | Janela de login (padrão 15 min) |
| `AUTH_LOGIN_LIMIT_PER_IP` | Logins/IP por janela (padrão 60) |
| `AUTH_LOGIN_LIMIT_PER_ACCOUNT_IP` | Logins por conta+IP/janela (padrão 5) |
| `AUTH_REGISTER_RATE_WINDOW` | Janela de cadastro (padrão 1 hora) |
| `AUTH_REGISTER_LIMIT_PER_IP` | Cadastros/IP por janela (padrão 5) |
| `AUTH_REFRESH_RATE_WINDOW` | Janela de refresh (padrão 15 min) |
| `AUTH_REFRESH_LIMIT_PER_IP` | Refresh/IP por janela (padrão 30) |
| `AUTH_RATE_LIMIT_RETENTION` | Retenção dos buckets (padrão 24 horas) |
| `AUTH_RATE_LIMIT_CLEANUP_DELAY_MS` | Intervalo de limpeza (padrão 3.600.000 ms) |
| `AUTH_RATE_LIMIT_TRUST_FORWARDED_FOR` | Confiar em X-Forwarded-For (padrão false; só habilite com proxy confiável) |
| `PORT` | Porta HTTP (padrão 8080) |

Gere `JWT_SECRET` localmente com `openssl rand -base64 32` ou com `[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))` no PowerShell. Em produção, configurar no secret manager do host. Nunca inserir o valor em Git, README ou logs.

Configure `CORS_ALLOWED_ORIGINS` com os domínios completos, por exemplo `https://app.vigora.com.br,https://www.vigora.com.br`. Não use `*`; a lista é comparada com as origens exatas. CORS permite somente métodos da API e headers `Authorization`, `Content-Type` e `Accept`, expõe `Retry-After` e `Content-Disposition`, e não permite credenciais/cookies. O padrão vazio bloqueia CORS cross-origin; clientes nativos não são afetados.

O backend envia e-mails pela API transacional do Brevo em HTTPS (porta 443), sem abrir conexão SMTP. Configure `BREVO_API_KEY` como segredo e use um endereço remetente validado no Brevo em `PASSWORD_RESET_MAIL_FROM` e `EMAIL_VERIFICATION_MAIL_FROM`. Não coloque credenciais no repositório. Em produção, use URL HTTPS do app ou os deep links nativos já configurados.

## Ambiente local com Docker Compose

O compose.yaml inicia MySQL 8.4 e API em containers separados. O serviço da API só inicia depois do health check do banco; então Spring Boot conecta e Flyway aplica V1–V15. O Hibernate permanece em ddl-auto=validate.

- Copie .env.example para .env e substitua as senhas de exemplo.
- Gere JWT_SECRET com 32 bytes aleatórios codificados em Base64.
- Execute docker compose up --build -d e acompanhe docker compose logs -f api.
- API: http://localhost:8080; health check: /actuator/health.
- O volume vigora_mysql_data mantém os dados entre reinicializações. docker compose down -v apaga o volume.
- O MySQL não publica a porta 3306 no host, evitando conflito com uma instalação local.
- Não versione o arquivo .env. A chave Brevo é opcional no desenvolvimento, mas necessária para testar envio de recuperação e confirmação por e-mail.

## Banco

- Alvo: MySQL 8.4.
- Flyway executa V1–V15 em ordem numérica.
- `ddl-auto=validate`, `open-in-view=false` e timezone JDBC/Hibernate UTC.
- O banco de produção deve aceitar conexões apenas do backend e de operadores autorizados.
- Backups automatizados, retenção, criptografia e restauração de teste devem estar configurados no provedor.
- Testar migrations primeiro numa cópia do banco e observar locks/tempo de execução antes de release.

## CI

Workflow `Backend CI`: Maven `clean verify`, Java 21 e serviço MySQL 8.4.

Workflow `Database migrations`: cria banco vazio MySQL 8.4, aplica V1–V15 e verifica schema, catálogo, recuperação de senha, unicidade, sessão ativa e ordem transacional de exclusão.

Comandos:

    ./mvnw clean verify
    ./mvnw -DskipTests package

## Segurança operacional antes de expor publicamente

1. HTTPS obrigatório e `CORS_ALLOWED_ORIGINS` configurado com as origens oficiais exatas do cliente web.
2. O backend aplica rate limiting compartilhado em MySQL para register/login/refresh e recuperação de senha; mantenha também limites no gateway/WAF para absorver flood antes da aplicação.
3. Use `X-Forwarded-For` somente quando o proxy sobrescrever o cabeçalho e o backend não puder ser acessado diretamente. A opção `AUTH_RATE_LIMIT_TRUST_FORWARDED_FOR` permanece false por padrão.
4. Guardar refresh token em armazenamento seguro no cliente Android; não usar local storage simples.
5. Não registrar Authorization headers, senhas, refresh tokens, tokens de recuperação, payloads alimentares ou medidas de saúde.
6. Revisar autorização por proprietário e executar testes HTTP entre usuários diferentes; a CI exercita CRUD de exercício/variação/alimento particular com dois usuários, além de preservar referências e snapshots após soft delete.
7. Configurar backups e testar restauração.
8. Definir retenção, atendimento a titulares e revisão jurídica/LGPD para dados pessoais sensíveis.
9. Configurar monitoramento de latência, pool de conexões, threads e disponibilidade MySQL.
10. Revisar tamanho máximo de requests, timeouts, pool JDBC e limites de paginação conforme uso esperado.

## Integrações fora desta entrega

O projeto ainda não configura armazenamento de mídia/objetos/CDN, processamento de uploads, fornecedor de IA, barcode/Open Food Facts ou workers. Não configure endpoints para essas integrações até que o provedor e suas credenciais tenham sido definidos. Health check Actuator existe; métricas e dashboards de produção precisam de configuração e revisão.

## Checklist de release

- [ ] Configurar CORS, TLS, rate limit, monitoramento, backups e alertas no host real.
- [ ] Configurar e testar a API transacional Brevo, o remetente verificado e o deep link/URL HTTPS de recuperação de senha e confirmação.
- [ ] Implementar e validar verificação de e-mail antes de abrir cadastro público.
- [ ] Executar testes de integração HTTP dos controladores e isolamento entre usuários (catálogos, fichas, refeições e metas).
- [ ] Validar exclusão/exportação com política de retenção aprovada.
- [ ] Executar smoke test de cadastro, login, refresh, recuperação, criação/edição/reordenação de ficha, sessão, criação/edição de refeição, metas e exclusão num ambiente de staging.
- [ ] Revisão de segurança e privacidade aprovada.
