# Módulo de identidade

## Escopo

Identity implementa cadastro, autenticação, validação JWT, rotação de refresh token, recuperação de senha, permissões e ciclo de vida dos dados do usuário.

## Autenticação e segurança

- Senhas com BCrypt work factor 12, mínimo de 8 caracteres e máximo de 72 bytes UTF-8.
- Access token HS256, 15 minutos por padrão; issuer validado.
- Refresh tokens aleatórios opacos, armazenados como SHA-256; duração padrão 30 dias, rotação sob lock e revogação da família quando há reutilização de token revogado.
- API stateless. Rotas privadas exigem `Authorization: Bearer <accessToken>`.
- CORS usa allowlist de origens HTTP(S) exatas via `CORS_ALLOWED_ORIGINS`; curingas, caminhos, credenciais e query strings são recusados. Sem configuração, o acesso cross-origin de browsers permanece desabilitado. Cookies/credenciais CORS não são permitidos.
- Falhas de login apresentam resposta genérica.
- Login, cadastro, refresh, recuperação de senha e confirmação de e-mail aplicam rate limiting compartilhado via MySQL; os identificadores são armazenados como HMAC-SHA256, nunca como e-mail/IP em texto puro.
- Limites padrão: login 60/IP e 5 por combinação conta+IP por janela de 15 minutos; cadastro 5/IP por hora; refresh 30/IP por 15 minutos; solicitação de recuperação 5/IP por 15 minutos; conclusão da recuperação 10/IP por 15 minutos.
- Solicitação de confirmação e consumo de token também são limitados a 5 e 10 tentativas por IP, respectivamente, por janela de 15 minutos.
- Excesso de tentativas retorna HTTP 429, Problem Details e cabeçalho `Retry-After`. Buckets expirados são removidos periodicamente.
- O IP remoto é usado por padrão. `X-Forwarded-For` é ignorado; só pode ser confiado com `AUTH_RATE_LIMIT_TRUST_FORWARDED_FOR=true` quando o proxy de borda sobrescreve esse cabeçalho e o backend não é acessível diretamente.
- A role padrão no cadastro é USER. Códigos de permissão são carregados nas claims do JWT.
- Respostas de domínio e validação usam Problem Details; erros inesperados não expõem SQL ou stack trace.

## Confirmação de e-mail

- O cadastro mobile solicita um link de confirmação após registrar os consentimentos legais.
- `POST /api/v1/auth/email/verification/request` envia novamente o link sem revelar se o e-mail pertence a uma conta.
- `POST /api/v1/auth/email/verification/confirm` consome o token temporário, de uso único, e grava `usuarios.email_verificado_em`.
- Contas criadas por senha recebem um access token restrito até a confirmação: somente o registro do consentimento legal pode ser feito com esse token. As demais rotas autenticadas exigem a claim `email_verified=true`.
- O login por e-mail/senha responde HTTP 403 com `EMAIL_NOT_VERIFIED` enquanto o endereço não estiver confirmado. Após a confirmação, o app rotaciona o refresh token para receber um access token com a claim atualizada.
- O link nativo usa `vigora://verify-email?token=...`. Configure `BREVO_API_KEY`, `BREVO_SENDER_NAME`, `EMAIL_VERIFICATION_MAIL_FROM` (ou `PASSWORD_RESET_MAIL_FROM`) e `EMAIL_VERIFICATION_URL`. O envio usa a API HTTPS do Brevo (porta 443), sem conexão SMTP.

## Autenticação com Google

- `POST /api/v1/auth/google/login` valida o ID Token do Google e autentica uma conta VIGORA existente com o mesmo e-mail verificado.
- `POST /api/v1/auth/google/register` cria uma conta com e-mail já verificado e grava o aceite dos Termos de Uso/Política de Privacidade na mesma transação.
- O backend valida assinatura e validade temporal pelo JWKS oficial do Google, além de emissor, audiência, `azp`, `sub` e `email_verified=true`. O ID Token nunca é aceito apenas com base no e-mail enviado pelo cliente.
- Configure `GOOGLE_OAUTH_CLIENT_IDS` com os OAuth Client IDs separados por vírgula: Web e Android (e iOS, quando habilitado). A audiência deve corresponder ao Web Client ID usado para obter o ID Token; o Android Client ID também é aceito como `azp`.
- O mobile envia o ID Token ao backend e armazena a sessão VIGORA (access token + refresh token). O app nunca recebe nem armazena um Client Secret do Google.

## Recuperação de senha

- `POST /api/v1/auth/password/forgot` sempre responde HTTP 202 com uma mensagem genérica para não revelar se um e-mail existe.
- `POST /api/v1/auth/password/reset` recebe o token e a nova senha.
- O token tem 256 bits aleatórios, é enviado por e-mail, persiste somente como SHA-256, expira em 30 minutos por padrão e só pode ser consumido uma vez.
- Uma nova solicitação invalida links anteriores da mesma conta. A conclusão altera a senha e revoga todas as sessões de refresh da conta.
- Tokens inválidos, expirados, usados ou associados a contas inativas recebem o mesmo erro.
- O recurso falha fechado com HTTP 503 quando a chave da API Brevo, o remetente verificado ou a URL do cliente não estão configurados. Falhas do provedor não persistem um novo token.
- Configure `BREVO_API_KEY`, `BREVO_SENDER_NAME`, `PASSWORD_RESET_MAIL_FROM`, `PASSWORD_RESET_URL` e, opcionalmente, `PASSWORD_RESET_TOKEN_TTL`. Use uma URL HTTPS quando houver uma página web de recuperação ou o deep link nativo `vigora://reset-password` para abrir o aplicativo.

## Variáveis

`JWT_SECRET` é obrigatório: Base64 com ao menos 32 bytes aleatórios. Gere com `openssl rand -base64 32`. Opcionalmente, `JWT_ISSUER` (padrão `vigora-backend`), `JWT_ACCESS_TOKEN_TTL` (padrão `PT15M`) e `JWT_REFRESH_TOKEN_TTL` (padrão `P30D`). Os limites podem ser ajustados por `AUTH_LOGIN_RATE_WINDOW`, `AUTH_LOGIN_LIMIT_PER_IP`, `AUTH_LOGIN_LIMIT_PER_ACCOUNT_IP`, `AUTH_REGISTER_RATE_WINDOW`, `AUTH_REGISTER_LIMIT_PER_IP`, `AUTH_REFRESH_RATE_WINDOW`, `AUTH_REFRESH_LIMIT_PER_IP`, `AUTH_RATE_LIMIT_RETENTION`, `AUTH_RATE_LIMIT_CLEANUP_DELAY_MS` e `AUTH_RATE_LIMIT_TRUST_FORWARDED_FOR`. Banco por `DB_URL`, `DB_USERNAME` e `DB_PASSWORD` (`JWT_SECRET` também protege os fingerprints HMAC da limitação de tentativas).

## Endpoints

| Método | Caminho | Permissão |
|---|---|---|
| POST | `/api/v1/auth/register` | Público |
| POST | `/api/v1/auth/login` | Público |
| POST | `/api/v1/auth/refresh` | Público (refresh token) |
| POST | `/api/v1/auth/logout` | Público (revoga refresh token) |
| POST | `/api/v1/auth/password/forgot` | Público (rate limited) |
| POST | `/api/v1/auth/password/reset` | Público (token de uso único, rate limited) |
| POST | `/api/v1/auth/email/verification/request` | Público (rate limited, resposta genérica) |
| POST | `/api/v1/auth/email/verification/confirm` | Público (token de uso único, rate limited) |
| POST | `/api/v1/auth/google/login` | Público (ID Token Google validado, rate limited) |
| POST | `/api/v1/auth/google/register` | Público (ID Token + aceite legal, rate limited) |
| GET | `/api/v1/users/me` | `USER_READ_SELF` |
| GET | `/api/v1/users/me/profile` | `PROFILE_READ_SELF` |
| PUT | `/api/v1/users/me/profile` | `PROFILE_UPDATE_SELF` |
| GET/POST | `/api/v1/users/me/measures` | `PROFILE_READ_SELF` / `PROFILE_UPDATE_SELF` |
| GET/POST | `/api/v1/users/me/objectives` | `PROFILE_READ_SELF` / `PROFILE_UPDATE_SELF` |
| PATCH | `/api/v1/users/me/objectives/{id}/status` | `PROFILE_UPDATE_SELF` |
| GET/POST | `/api/v1/users/me/restrictions` | `PROFILE_READ_SELF` / `PROFILE_UPDATE_SELF` |
| DELETE | `/api/v1/users/me/restrictions/{id}` | `PROFILE_UPDATE_SELF` |
| GET/POST | `/api/v1/users/me/consents` | `PROFILE_READ_SELF` / `PROFILE_UPDATE_SELF` |
| DELETE | `/api/v1/users/me/consents/{id}` | `PROFILE_UPDATE_SELF` |
| GET | `/api/v1/users/me/export` | `USER_READ_SELF` |
| DELETE | `/api/v1/users/me` | `USER_UPDATE_SELF` (senha necessária) |

O perfil mantém data de nascimento, altura, nível de atividade e fuso. O IMC é uma razão calculada quando existem altura e peso, não é diagnóstico médico. Medidas, objetivos e restrições ficam isolados por usuário. Consentimentos preservam versão, finalidade, aceite e revogação.

## Exportação e exclusão

A exportação produz JSON contendo a conta, perfil, medidas, objetivos, consentimentos, restrições, fichas, exercícios/variações privadas, sessões e séries, alimentos particulares, refeições, snapshots e metas. Hash de senha e tokens não são exportados.

A exclusão exige a senha atual e remove sessão/ficha/variação/exercício particular em ordem compatível com as FKs; dados dependentes de perfil/nutrição são removidos por cascata. A tabela `solicitacoes_exclusao_conta` conserva registro operacional sem manter vínculo com a conta removida. A política de retenção definitiva precisa ser aprovada para o ambiente real antes do lançamento.

## Limites antes da produção

MFA ainda não faz parte do backend. A chave da API transacional do Brevo e um remetente verificado são necessários para habilitar recuperação de senha e confirmação de e-mail em produção. A autenticação Google requer os OAuth Client IDs corretos no Google Cloud Console e em `GOOGLE_OAUTH_CLIENT_IDS` no ambiente do backend. O rate limiting da aplicação é compartilhado pelo banco, mas um gateway/WAF de borda continua recomendado para absorver tráfego volumoso antes de chegar à JVM e ao MySQL. Antes do cadastro público, conclua revisão de privacidade/LGPD. Access tokens já emitidos permanecem válidos até sua expiração curta; após recuperação, refresh tokens são revogados e o cliente deve autenticar novamente.
