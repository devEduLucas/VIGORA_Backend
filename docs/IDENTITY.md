# Módulo de identidade

## Escopo

Identity implementa cadastro, autenticação, validação JWT, rotação de refresh token, permissões e ciclo de vida dos dados do usuário.

## Autenticação e segurança

- Senhas com BCrypt work factor 12, mínimo de 12 caracteres e máximo de 72 bytes UTF-8.
- Access token HS256, 15 minutos por padrão; issuer validado.
- Refresh tokens aleatórios opacos, armazenados como SHA-256; duração padrão 30 dias, rotação sob lock e revogação da família quando há reutilização de token revogado.
- API stateless. Rotas privadas exigem `Authorization: Bearer <accessToken>`.
- Falhas de login apresentam resposta genérica.
- A role padrão no cadastro é USER. Códigos de permissão são carregados nas claims do JWT.
- Respostas de domínio e validação usam Problem Details; erros inesperados não expõem SQL ou stack trace.

## Variáveis

`JWT_SECRET` é obrigatório: Base64 com ao menos 32 bytes aleatórios. Gere com `openssl rand -base64 32`. Opcionalmente, `JWT_ISSUER` (padrão `vigora-backend`), `JWT_ACCESS_TOKEN_TTL` (padrão `PT15M`) e `JWT_REFRESH_TOKEN_TTL` (padrão `P30D`). Banco por `DB_URL`, `DB_USERNAME) e `DB_PASSWORD`.

## Endpoints

| Método | Caminho | Permissão |
|---|---|---|
| POST | `/api/v1/auth/register` | Público |
| POST | `/api/v1/auth/login` | Público |
| POST | `/api/v1/auth/refresh` | Público (refresh token) |
| POST | `/api/v1/auth/logout` | Público (revoga refresh token) |
| GET | `/api/v1/users/me` | Autenticado |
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

Não estão incluídos recuperação de senha, verificação de e-mail, login social, limitação de tentativas no próprio aplicativo, bloqueio progressivo de conta, MFA ou painel de administração de usuários. Configure rate limiting de borda e conclua revisão de privacidade/LGPD antes do cadastro público. Tokens já emitidos continuam válidos até a expiração curta do access token; clientes devem apagar tokens locais ao solicitar exclusão.
