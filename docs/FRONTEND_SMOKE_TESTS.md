# Smoke tests de integração — frontend VIGORA

Executar em staging com SMTP real, HTTPS e banco de teste. Usar contas/dados descartáveis.

## Identidade

- [ ] Cadastrar conta: confirmar HTTP 201, mensagem de verificação e ausência de access/refresh token.
- [ ] Tentar login antes de confirmar: deve falhar com 401.
- [ ] Solicitar reenvio para conta pendente e e-mail desconhecido: ambos retornam HTTP 202 e mensagem idêntica.
- [ ] Abrir o link enviado por e-mail e confirmar com o token: HTTP 204.
- [ ] Reutilizar token confirmado ou substituído: HTTP 400 com `INVALID_EMAIL_VERIFICATION_TOKEN`.
- [ ] Fazer login após confirmação; guardar access e refresh token no armazenamento seguro do cliente.
- [ ] Renovar a sessão; verificar substituição do refresh token e rejeição do token antigo.
- [ ] Enviar novamente o refresh antigo: confirmar que a família de refresh tokens é revogada e pedir novo login.
- [ ] Solicitar redefinição de senha e concluir com o link recebido; validar senha antiga recusada e nova aceita.
- [ ] Testar timeout/indisponibilidade SMTP: cadastro deve falhar fechado com 503 sem conta parcialmente criada; reenvio deve preservar link anterior.

## Perfil e conta

- [ ] Ler e atualizar perfil em `/api/v1/users/me/profile`; alterar fuso horário e conferir formato de data/horário.
- [ ] Criar/consultar medidas, objetivos, restrições e consentimentos.
- [ ] Baixar `/api/v1/users/me/export`; confirmar os dados esperados e a ausência de senha/hash/tokens.
- [ ] Excluir conta usando senha incorreta: deve ser recusado sem alteração.
- [ ] Excluir conta com senha correta: HTTP 204; access token atual expira em até seu TTL (padrão 15 min) e novo login/refresh deixa de funcionar.

## Treinamento

- [ ] Listar catálogo oficial e criar exercício/variação particular.
- [ ] Tentar acessar/alterar exercício particular de outro usuário: deve responder como não encontrado/sem acesso.
- [ ] Criar ficha, dias, exercícios planejados e prescrições; editar e reordenar dias/exercícios.
- [ ] Enviar reordenação parcial, com IDs duplicados e com ID de outra ficha: deve retornar erro sem modificar a ordenação existente.
- [ ] Iniciar uma sessão e sincronizar novamente o mesmo UUID/payload: deve retornar a sessão idempotente.
- [ ] Reutilizar UUID com payload diferente; tentar segunda sessão ativa; concluir/cancelar sessão e validar estados.
- [ ] Editar/excluir a ficha após concluir sessão: snapshots da sessão histórica devem permanecer iguais.

## Nutrição

- [ ] Consultar o catálogo TACO e criar alimento particular com nutrientes/porções.
- [ ] Criar refeição e validar cálculo de macros, conversões e nutrientes ausentes.
- [ ] Editar refeição: itens/snapshots devem ser substituídos atomicamente; fuso horário original deve permanecer.
- [ ] Editar/excluir logicamente alimento particular: refeições históricas não devem ser recalculadas.
- [ ] Criar/editar/encerrar metas; tentar períodos sobrepostos e confirmar HTTP 409.
- [ ] Validar resumo diário para usuário em `America/Sao_Paulo` e em outro fuso.

## Segurança e operação

- [ ] Executar cada fluxo com dois usuários e tentar escrita cruzada.
- [ ] Confirmar rate limiting em login, cadastro, refresh, verificação de e-mail e recuperação de senha (HTTP 429/Retry-After).
- [ ] Confirmar CORS somente para origens configuradas e preflight OPTIONS.
- [ ] Confirmar que logs, erros e respostas nunca retornam hashes, refresh tokens ou tokens de verificação.
- [ ] Validar health/readiness, métricas/logs, backups e restauração em staging.
