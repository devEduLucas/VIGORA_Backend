# VIGORA — Identity module

## Scope

The initial identity module provides account registration, credential authentication, access-token validation, refresh-token rotation, role/permission checks and the authenticated user's own profile summary.

It deliberately does not implement password recovery, social login, user administration endpoints or a full audit trail.

## Persistence

- \`usuarios\`, \`papeis\` and \`usuario_papeis\` reuse the approved V1 baseline.
- \`refresh_tokens\` stores only SHA-256 hashes of opaque refresh tokens. Raw refresh tokens are returned once to the client and are never persisted.
- V8 adds \`permissoes\` and \`papel_permissoes\`; V1-V7 are not modified.
- JPA associations are LAZY. Repository methods use EntityGraph or explicit fetch joins when authentication requires roles and permissions.

## Authentication model

- Passwords are encoded with BCrypt work factor 12.
- Passwords must contain at least 12 characters. The UTF-8 representation is capped at BCrypt's 72-byte input limit.
- Access tokens are HS256 JWTs with a 15-minute default lifetime.
- Refresh tokens are random opaque values, stored as SHA-256 hashes, with a 30-day default lifetime.
- Refresh-token rotation locks the current token row. Reuse of an already rotated token revokes the active token family.
- The API is stateless and accepts access tokens in the \`Authorization: Bearer\` header.
- User status must be ATIVO to authenticate.

## Required environment variables

The application requires \`JWT_SECRET\`: a Base64-encoded secret containing at least 32 random bytes. Generate one locally with:

\`\`\`bash
openssl rand -base64 32
\`\`\`

Do not commit the generated value. Optional overrides:

| Variable | Default |
|---|---|
| \`JWT_ISSUER\` | \`vigora-backend\` |
| \`JWT_ACCESS_TOKEN_TTL\` | \`PT15M\` |
| \`JWT_REFRESH_TOKEN_TTL\` | \`P30D\` |

The datasource continues to use \`DB_URL\`, \`DB_USERNAME\` and \`DB_PASSWORD\`.

## API endpoints

| Method | Path | Purpose |
|---|---|---|
| POST | \`/api/v1/auth/register\` | Create a USER account and issue tokens |
| POST | \`/api/v1/auth/login\` | Authenticate email and password |
| POST | \`/api/v1/auth/refresh\` | Rotate a refresh token and issue a new access token |
| POST | \`/api/v1/auth/logout\` | Revoke the presented refresh-token family |
| GET | \`/api/v1/users/me\` | Return the authenticated user's non-sensitive profile summary |

Register request:

\`\`\`json
{
  "nomeCompleto": "Example User",
  "email": "user@example.com",
  "senha": "a-long-unique-password"
}
\`\`\`

Login request:

\`\`\`json
{
  "email": "user@example.com",
  "senha": "a-long-unique-password"
}
\`\`\`

Refresh and logout requests contain a \`refreshToken\` field.

Authentication and validation failures use RFC 9457 Problem Details. Login failures always return the same message for unknown users, incorrect passwords and inactive accounts.

## Permissions

The initial USER role receives only self-service permissions and permissions needed by the planned training/nutrition user flows. ADMIN receives the complete seeded permission catalog. New domain endpoints should use \`@PreAuthorize("hasAuthority('PERMISSION_CODE')")\` or \`AuthorizationService.requirePermission\`.

Permissions are included in the short-lived access token. Changes to role assignments take effect when a new access token is issued; keep the access-token lifetime short and revoke refresh-token families when account access must be terminated.

## Production review checklist

- Configure a unique randomly generated \`JWT_SECRET\` in the secret manager.
- Use HTTPS and store refresh tokens in the mobile platform's secure storage.
- Configure request rate limiting at the edge for registration and login.
- Review account lockout, email verification and operational alerting before public launch.
- Decide the final account deletion, retention and consent workflows before implementing them.
