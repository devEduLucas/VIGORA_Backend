# Módulo de identidade

## Escopo

Identity implementa cadastro com verificação de e-mail, autenticação, validação JWT, rotação de refresh token, recuperação de senha, permissões e ciclo de vida dos dados do usuário.

## Autenticação e segurança

- Senhas com BCrypt work factor 12, mínimo de 12 caracteres e máximo de 72 bytes UTF-8.
- Access token HS256, 15 minutos por padrão; issuer validado.
- Refresh tokens aleatórios opacos, armazenados como SHA-256; duração padrão 30 dias, rotação sob lock e revogação da família quando há reutilização de token revogado.
- O cadastro cria a conta com status PENDENTE; nenhum access token ou refresh token é emitido antes da confirmação do endereço de e-mail.
- API stateless. Rotas privadas exigem `Authorization: Bearer <accessToken>`.
- CORS usa allowlist de origens HTTP(S) exatas via `CORS_ALLOWED_ORIGINS`; curingas, caminhos, credenciais e query strings são recusados. Sem configuração, o acesso cross-origin de browsers permanece desabilitado. Cookies/credenciais CORS não são permitidos.
- Falhas de login apresentam resposta genérica.
- Login, cadastro, refresh, verificação de e-mail e recuperação de senha aplicam rate limiting compartilhado via MySQL; os identificadores são armazenados como HMAC-SHA256, nunca como e-mail/IP em texto puro.
- Limites padrão: login 60/IP e 5 por combinação conta+IP por janela de 15 minutos; cadastro 5/IP por hora; refresh 30/IP por 15 minutos; solicitação de verificação 5/IP e 3 por conta+IP por 15 minutos; confirmação de e-mail 10/IP por 15 minutos; solicitação de recuperação 5/IP por 15 minutos; conclusão da recuperação 10/IP por 15 minutos.
- Excesso de tentativas retorna HTTP 429, Problem Details e cabeçalho `Retry-After`. Buckets expirados são removidos periodicamente.
- O IP remoto é usado por padrão. `X-Forwarded-For` é ignorado; só pode ser confiado com `AUTH_RATE_LIMIT_TRUST_FORWARDED_FOR=true` quando o proxy de borda sobrescreve esse cabeçalho e o backend não é acessível diretamente.
- A role padrão no cadastro é USER. Códigos de permissão são carregados nas claims do JWT.
- Respostas de domínio e validação usam Problem Details; erros inesperados não expõem SQL ou stack trace.


## Verificação de e-mail

- POST /api/v1/auth/register cria uma conta PENDENTE e responde HTTP 201 com emailVerificationRequired=true. A resposta não contém access token nem refresh token.
- POST /api/v1/auth/email/verification/request responde HTTP 202 com mensagem genérica, sem revelar se o endereço existe, já está verificado ou possui uma conta pendente.
- POST /api/v1/auth/email/verification/confirm recebe um token de uso único e responde HTTP 204 quando a confirmação é concluída.
- O token tem 256 bits aleatórios, usa Base64 URL-safe, é armazenado somente como SHA-256, expira em 24 horas por padrão (configurável até 72 horas) e só pode ser consumido uma vez.
- Solicitar um novo link invalida tokens anteriores da mesma conta. Tokens expirados, usados, substituídos ou desconhecidos recebem o mesmo erro INVALID_EMAIL_VERIFICATION_TOKEN.
- Login, emissão/rotação de refresh tokens e solicitação/consumo de recuperação de senha exigem status ATIVO e email_verificado_em preenchido. A migration V16 marca contas que já estavam ativas como verificadas, evitando bloquear usuários existentes.
- O cadastro falha fechado com HTTP 503 quando SMTP, remetente ou URL de confirmação não estão configurados. Se a entrega inicial falhar, a transação de criação da conta é revertida. Falhas no reenvio não invalidam o link anterior.
- Configure EMAIL_VERIFICATION_TOKEN_TTL, EMAIL_VERIFICATION_MAIL_FROM e EMAIL_VERIFICATION_URL. O envio utiliza o MAIL_HOST compartilhado com a recuperação de senha. A URL deve ser HTTPS; HTTP é aceito somente para localhost/127.0.0.1 em desenvolvimento.

## Recuperação de senha

- `POST /api/v1/auth/password/forgot` sempre responde HTTP 202 com uma mensagem genérica para não revelar se um e-mail existe.
- `POST /api/v1/auth/password/reset` recebe o token e a nova senha.
- O token tem 256 bits aleatórios, é enviado por e-mail, persiste somente como SHA-256, expira em 30 minutos por padrão e só pode ser consumido uma vez.
- Uma nova solicitação invalida links anteriores da mesma conta. A conclusão altera a senha e revoga todas as sessões de refresh da conta.
- Tokens inválidos, expirados, usados ou associados a contas inativas recebem o mesmo erro.
- O recurso falha fechado com HTTP 503 quando SMTP, remetente ou URL do cliente não estão configurados. Falhas do provedor não persistem um novo token.
- Configure `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `PASSWORD_RESET_MAIL_FROM`, `PASSWORD_RESET_URL` e, opcionalmente, `PASSWORD_RESET_TOKEN_TTL`. A URL deve ser HTTPS em produção.

## Variáveis

EMAIL_VERIFICATION_TOKEN_TTL (padrão PT24H), EMAIL_VERIFICATION_MAIL_FROM, EMAIL_VERIFICATION_URL (HTTPS em produção) e MAIL_HOST configuram a confirmação de e-mail. JWT_SECRET é obrigatório: Base64 com ao menos 32 bytes aleatórios. Gere com `openssl rand -base64 32`. Opcionalmente, `JWT_ISSUER` (padrão `vigora-backend`), `JWT_ACCESS_TOKEN_TTL` (padrão `PT15M`) e `JWT_REFRESH_TOKEN_TTL` (padrão `P30D`). Os limites podem ser ajustados por `AUTH_LOGIN_RATE_WINDOW`, `AUTH_LOGIN_LIMIT_PER_IP`, `AUTH_LOGIN_LIMIT_PER_ACCOUNT_IP`, `AUTH_REGISTER_RATE_WINDOW`, `AUTH_REGISTER_LIMIT_PER_IP`, `AUTH_REFRESH_RATE_WINDOW`, `AUTH_REFRESH_LIMIT_PER_IP`, `AUTH_RATE_LIMIT_RETENTION`, `AUTH_RATE_LIMIT_CLEANUP_DELAY_MS` e `AUTH_RATE_LIMIT_TRUST_FORWARDED_FOR`. Banco por `DB_URL`, `DB_USERNAME` e `DB_PASSWORD` (`JWT_SECRET` também protege os fingerprints HMAC da limitação de tentativas).

## Endpoints

| Método | Caminho | Permissão |
|---|---|---|
| POST | `/api/v1/auth/register` | Público; cria conta pendente, sem emitir tokens |
| POST | `/api/v1/auth/email/verification/request` | Público (resposta genérica, rate limited) |
| POST | `/api/v1/auth/email/verification/confirm` | Público (token de uso único, rate limited) |
| POST | `/api/v1/auth/login` | Público |
| POST | `/api/v1/auth/refresh` | Público (refresh token) |
| POST | `/api/v1/auth/logout` | Público (revoga refresh token) |
| POST | `/api/v1/auth/password/forgot` | Público (rate limited) |
| POST | `/api/v1/auth/password/reset` | Público (token de uso único, rate limited) |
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

MFA e login social continuam fora desta entrega. A confirmação de e-mail e a recuperação de senha dependem de um provedor SMTP real configurado e testado em produção. O rate limiting da aplicação é compartilhado pelo banco, mas um gateway/WAF de borda continua recomendado para absorver tráfego volumoso antes de chegar à JVM e ao MySQL. Antes do cadastro público, conclua revisão de privacidade/LGPD. Access tokens já emitidos permanecem válidos até sua expiração curta; após recuperação, refresh tokens são revogados e o cliente deve autenticar novamente.
