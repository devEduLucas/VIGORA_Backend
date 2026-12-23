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

## Banco

- Alvo: MySQL 8.4.
- Flyway executa V1–V15 em ordem numérica.
- `ddl-auto=validate`, `open-in-view=false) e timezone JDBC/Hibernate UTC.
- O banco de produção deve aceitar conexões apenas do backend e de operadores autorizados.
- Backups automatizados, retenção, criptografia e restauração de teste devem estar configurados no provedor.
- Testar migrations primeiro numa cópia do banco e observar locks/tempo de execução antes de release.

## CI

Workflow `Backend CI`: Maven `clean verify), Java 21 e serviço MySQL 8.4.

Workflow `Database migrations`: cria banco vazio MySQL 8.4, aplica V1–V15 e verifica schema, catálogo, unicidade, sessão ativa e ordem transacional de exclusão.

Comandos:

    ./mvnw clean verify
    ./mvnw -DskipTests package

## Segurança operacional antes de expor publicamente

1. HTTPS obrigatório e configuração explícita de CORS para os domínios oficiais do cliente web, quando aplicável.
2. O backend aplica rate limiting compartilhado em MySQL para register/login/refresh; mantenha também limites no gateway/WAF para absorver flood antes da aplicação.
3. Use `X-Forwarded-For` somente quando o proxy sobrescrever o cabeçalho e o backend não puder ser acessado diretamente. A opção `AUTH_RATE_LIMIT_TRUST_FORWARDED_FOR` permanece false por padrão.
4. Planejar verificação de e-mail, recuperação de senha e política de bloqueio de tentativas antes de abrir cadastro público.
4. Guardar refresh token em armazenamento seguro no cliente Android; não usar local storage simples.
5. Não registrar Authorization headers, senhas, refresh tokens, payloads alimentares ou medidas de saúde.
6. Revisar autorização por proprietário e executar testes HTTP entre usuários diferentes.
7. Configurar backups e testar restauração.
8. Definir retenção, atendimento a titulares e revisão jurídica/LGPD para dados pessoais sensíveis.
9. Configurar monitoramento de latência, pool de conexões, threads e disponibilidade MySQL.
10. Revisar tamanho máximo de requests, timeouts, pool JDBC e limites de paginação conforme uso esperado.

## Integrações fora desta entrega

O projeto ainda não configura armazenamento de mídia/objetos/CDN, processamento de uploads, fornecedor de IA, barcode/Open Food Facts ou workers. Não configure endpoints para essas integrações até que o provedor e suas credenciais tenham sido definidos. Health check Actuator existe; métricas e dashboards de produção precisam de configuração e revisão.

## Checklist de release

- [ ] Importar e validar dataset oficial TACO, com versão, código de origem e citação.
- [ ] Executar testes de integração dos controladores/repositórios em MySQL real.
- [ ] Testar isolamento de dados entre usuários em todas as rotas.
- [ ] Configurar CORS, TLS, rate limit, monitoramento, backups e alertas no host real.
- [ ] Validar exclusão/exportação com política de retenção aprovada.
- [ ] Executar smoke test de cadastro, login, refresh, ficha, sessão, refeição, meta e exclusão num ambiente de staging.
- [ ] Revisão de segurança e privacidade aprovada.
