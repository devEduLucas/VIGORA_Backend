# Integração do frontend com a API VIGORA

Este guia descreve os contratos presentes no backend implementado nas PRs #8 e #9. As PRs precisam ser integradas na ordem indicada antes de o ambiente baseado em `main` expor todos os endpoints.

## 1. Autenticação

### Cadastro

`POST /api/v1/auth/register`

Request:

```json
{
  "nomeCompleto": "Nome Sobrenome",
  "email": "pessoa@example.com",
  "senha": "SenhaSegura123!"
}
```

Response: HTTP 201.

```json
{
  "emailVerificationRequired": true,
  "message": "Conta criada. Confirme o endereço de e-mail enviado para ativar o acesso."
}
```

O cadastro **não** retorna access token nem refresh token. A conta permanece `PENDENTE` até a confirmação do e-mail.

### Reenvio da confirmação

`POST /api/v1/auth/email/verification/request`

```json
{ "email": "pessoa@example.com" }
```

Response HTTP 202 com mensagem genérica. A resposta não revela se o e-mail existe, já foi verificado ou tem uma conta pendente.

### Confirmar e-mail

A URL configurada em `EMAIL_VERIFICATION_URL` recebe o parâmetro `token`. A tela web/app deve ler esse parâmetro e chamar:

`POST /api/v1/auth/email/verification/confirm`

```json
{ "token": "<token recebido no link>" }
```

Response HTTP 204. Token inválido, expirado, substituído ou já consumido retorna Problem Details com `code=INVALID_EMAIL_VERIFICATION_TOKEN`.

### Login, refresh e logout

`POST /api/v1/auth/login`

```json
{ "email": "pessoa@example.com", "senha": "SenhaSegura123!" }
```

Response `AuthResponse`:

```json
{
  "accessToken": "<JWT>",
  "tokenType": "Bearer",
  "expiresIn": 900,
  "refreshToken": "<opaque-token>",
  "usuario": {
    "id": "<uuid>",
    "nomeCompleto": "Nome Sobrenome",
    "email": "pessoa@example.com",
    "papeis": ["USER"],
    "permissoes": ["USER_READ_SELF"]
  }
}
```

`POST /api/v1/auth/refresh` recebe `{"refreshToken":"..."}` e retorna um novo par de tokens. O refresh token anterior é invalidado; replay de token antigo revoga toda a família. Armazene refresh token somente em armazenamento seguro do cliente nativo e evite local storage simples.

`POST /api/v1/auth/logout` recebe `{"refreshToken":"..."}` e retorna HTTP 204.

### Recuperação de senha

- `POST /api/v1/auth/password/forgot`: body `{"email":"..."}`, response HTTP 202 genérica.
- `PASSWORD_RESET_URL` recebe `token` como parâmetro; a tela envia `POST /api/v1/auth/password/reset` com `{"token":"...","newPassword":"..." }`.
- A nova senha tem 12–72 caracteres; contas não verificadas não recebem nem consomem token de redefinição.

## 2. Conta e perfil

- `GET /api/v1/users/me/profile` e `PUT /api/v1/users/me/profile`: leitura/atualização de data de nascimento, altura, atividade e fuso horário.
- `GET/POST /api/v1/users/me/measures`: histórico paginado e criação de medidas corporais.
- `GET/POST /api/v1/users/me/objectives` e `PATCH /api/v1/users/me/objectives/{id}/status`: objetivos pessoais.
- `GET/POST /api/v1/users/me/restrictions` e `DELETE /api/v1/users/me/restrictions/{id}`: restrições/preferências alimentares.
- `GET/POST /api/v1/users/me/consents` e `DELETE /api/v1/users/me/consents/{id}`: registro/revogação de consentimentos.
- `GET /api/v1/users/me/export`: download `vigora-data-export.json` com os dados pessoais exportáveis; não inclui hash de senha nem tokens de autenticação.
- `DELETE /api/v1/users/me`: exige body `{"password":"senha atual"}`; response HTTP 204.

A exclusão é definitiva para a conta/dados removíveis e exige confirmação explícita no cliente. O registro operacional de exclusão permanece desvinculado do usuário.

## 3. Treinamento

Todos os endpoints requerem JWT com as permissões `WORKOUT_READ` ou `WORKOUT_WRITE`.

- Fichas: `GET/POST /api/v1/workouts`, `GET/PATCH/DELETE /api/v1/workouts/{id}`.
- Dias: `POST /api/v1/workouts/{id}/days`, `PUT /api/v1/workout-days/{id}`, `DELETE /api/v1/workout-days/{id}`.
- Reordenação de dias: `PUT /api/v1/workouts/{id}/days/order` com `{"orderedIds":["uuid-1","uuid-2"]}`.
- Exercícios planejados: `POST /api/v1/workout-days/{id}/exercises`, `PUT/DELETE /api/v1/workout-exercises/{id}`.
- Reordenação de exercícios: `PUT /api/v1/workout-days/{id}/exercises/order` com `orderedIds`.
- Sessões: `GET /api/v1/training-sessions`, `GET /api/v1/training-sessions/{id}`, `POST /api/v1/training-sessions/sync`, `POST /api/v1/training-sessions/{id}/complete` e `/cancel`.

Limites estruturais: até 100 dias por ficha, 100 exercícios planejados por dia e 100 prescrições por exercício. A reordenação deve enviar a lista completa dos IDs atuais, sem duplicatas. Sessões preservam snapshots históricos; editar a ficha depois não as altera.

## 4. Nutrição

Todos os endpoints requerem `NUTRITION_READ` ou `NUTRITION_WRITE`.

- Alimentos: `GET/POST /api/v1/nutrition/foods`, `GET/PUT/DELETE /api/v1/nutrition/foods/{id}`.
- Refeições: `GET/POST /api/v1/nutrition/meals`, `GET/PUT/DELETE /api/v1/nutrition/meals/{id}`.
- Metas: `POST /api/v1/nutrition/goals`, `PUT /api/v1/nutrition/goals/{id}`, `PATCH /api/v1/nutrition/goals/{id}/end`.
- Meta atual: `GET /api/v1/nutrition/goals/current?date=yyyy-MM-dd`.
- Resumo diário: `GET /api/v1/nutrition/summary/daily?date=yyyy-MM-dd`.

Refeições preservam snapshots de nutrientes/fonte e o fuso horário original. A substituição dos itens durante edição é atômica. Períodos de metas não podem se sobrepor para o mesmo usuário.

## 5. Paginação, datas e erros

- Listagens usam `page` (padrão 0) e `size` (padrão 20; máximo 100).
- Instantes de sessão/refeição usam ISO-8601; datas de vigência usam `yyyy-MM-dd`.
- O backend armazena instantes em UTC e calcula resumo diário no fuso do perfil.
- HTTP 400 indica payload/regra inválida; 401 autenticação ausente/inválida; 403 falta de permissão; 404 recurso não encontrado ou não pertencente ao usuário; 409 conflito de regra/estado; 429 rate limit; 503 entrega SMTP/configuração de verificação indisponível.
- Erros usam Problem Details e podem incluir `code`; use esse campo para mapear estados de UI sem depender do texto da mensagem.

## 6. Variáveis necessárias no ambiente

Backend: `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, `CORS_ALLOWED_ORIGINS`, `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `EMAIL_VERIFICATION_MAIL_FROM`, `EMAIL_VERIFICATION_URL`, `PASSWORD_RESET_MAIL_FROM` e `PASSWORD_RESET_URL`.

A URL de confirmação e recuperação deve usar HTTPS em ambiente real. SMTP, domínio remetente, CORS/TLS e deep links precisam ser testados em staging/produção; não são provisionados pelo código do backend.

## 7. Fora do MVP atual

Não presumir endpoints para login social/MFA, IA, barcode/Open Food Facts, upload/CDN de mídia, analytics avançado ou sincronização incremental. Essas integrações ainda exigem definição de produto/provedor e implementação própria.
