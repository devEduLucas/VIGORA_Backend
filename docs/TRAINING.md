# Módulo de treinamento

## Escopo implementado

O módulo usa os dados de catálogo das migrations V2/V6/V7 e os agregados de fichas e sessões das migrations V3. O usuário autenticado só consegue consultar exercícios globais ou exercícios/variações pertencentes a ele.

### Catálogo

| Método | Rota | Permissão | Descrição |
|---|---|---|---|
| GET | `/api/v1/exercises` | `EXERCISE_READ` | Busca paginada por nome/slug e categoria |
| GET | `/api/v1/exercises/{id}` | `EXERCISE_READ` | Detalhe e variações visíveis ao usuário |
| POST | `/api/v1/exercises` | `EXERCISE_WRITE_SELF` | Cria exercício particular |
| PUT | `/api/v1/exercises/{id}` | `EXERCISE_WRITE_SELF` | Substitui os dados editáveis do exercício particular |
| DELETE | `/api/v1/exercises/{id}` | `EXERCISE_WRITE_SELF` | Desativa logicamente o exercício particular e suas variações particulares |
| POST | `/api/v1/exercises/{id}/variations` | `EXERCISE_WRITE_SELF` | Cria variação particular |
| PUT | `/api/v1/exercises/{id}/variations/{variationId}` | `EXERCISE_WRITE_SELF` | Substitui os dados e associações da variação particular |
| DELETE | `/api/v1/exercises/{id}/variations/{variationId}` | `EXERCISE_WRITE_SELF` | Desativa logicamente a variação particular |
| GET | `/api/v1/muscle-groups` | `EXERCISE_READ` | Lista grupos musculares |
| GET | `/api/v1/equipment` | `EXERCISE_READ` | Lista equipamentos ativos |

A API valida identificadores slug, categorias, dificuldade, grupo muscular, prioridade, equipamentos e duplicidades. Um exercício global ou uma variação global não pode ser alterado por usuário comum; o endpoint de criação sempre grava o proprietário autenticado. Os PUTs são substituições completas dos campos editáveis, não atualizações parciais. A exclusão de exercício/variação particular é lógica: define status inativo e data de exclusão, preservando IDs ainda referenciados por fichas e sessões históricas. Ao excluir um exercício, suas variações particulares também são desativadas. A migration V9 associa `EXERCISE_WRITE_SELF` aos papéis USER e ADMIN, sem conceder a permissão de manutenção do catálogo oficial.

As listagens aceitam `q`, `category`, `page` e `size`. O limite de página é 100 itens.

### Fichas de treino

| Método | Rota | Permissão |
|---|---|---|
| GET | `/api/v1/workouts?page=0&size=20` | `WORKOUT_READ` |
| POST | `/api/v1/workouts` | `WORKOUT_WRITE` |
| GET | `/api/v1/workouts/{id}` | `WORKOUT_READ` |
| PATCH | `/api/v1/workouts/{id}` | `WORKOUT_WRITE` |
| DELETE | `/api/v1/workouts/{id}` | `WORKOUT_WRITE` |
| POST | `/api/v1/workouts/{id}/days` | `WORKOUT_WRITE` |
| PUT | `/api/v1/workouts/{id}/days/order` | `WORKOUT_WRITE` |
| PUT | `/api/v1/workout-days/{id}` | `WORKOUT_WRITE` |
| POST | `/api/v1/workout-days/{id}/exercises` | `WORKOUT_WRITE` |
| PUT | `/api/v1/workout-days/{id}/exercises/order` | `WORKOUT_WRITE` |
| PUT | `/api/v1/workout-exercises/{id}` | `WORKOUT_WRITE` |
| DELETE | `/api/v1/workout-days/{id}` | `WORKOUT_WRITE` |
| DELETE | `/api/v1/workout-exercises/{id}` | `WORKOUT_WRITE` |

A ficha pertence ao usuário que a criou. Cada dia e exercício recebe uma ordem gerada pelo servidor. A inclusão de dias/exercícios bloqueia a linha agregadora em transação antes de calcular a próxima ordem, reduzindo colisões concorrentes. O limite atual é de 100 dias por ficha e 100 exercícios por dia. PUT de dia e exercício planejado substitui os campos editáveis e as prescrições da entidade. As operações de reordenação exigem a lista completa e sem IDs repetidos; o serviço aplica uma faixa temporária de posições dentro da mesma transação para evitar colisões nos índices únicos. A prescrição aceita repetições mínima/máxima, carga-alvo, descanso, duração, distância, RPE e observações; o intervalo de repetições e as ordens são validados.

A exclusão da ficha é lógica, para não reescrever o histórico. A exclusão de um dia/exercício remove a estrutura planejada e mantém os snapshots da sessão já executada, conforme as FKs do schema.

### Sessões e sincronização offline

| Método | Rota | Permissão |
|---|---|---|
| GET | `/api/v1/training-sessions?page=0&size=20` | `WORKOUT_READ` |
| GET | `/api/v1/training-sessions/{id}` | `WORKOUT_READ` |
| POST | `/api/v1/training-sessions/sync` | `WORKOUT_WRITE` |
| POST | `/api/v1/training-sessions/{id}/complete` | `WORKOUT_WRITE` |
| POST | `/api/v1/training-sessions/{id}/cancel` | `WORKOUT_WRITE` |

A sincronização recebe UUIDs do cliente para sessão, exercícios executados e séries. A V10 armazena o SHA-256 da representação do request. Reenviar o mesmo UUID com o mesmo conteúdo retorna a sessão já persistida; reutilizá-lo com outro conteúdo retorna `409 IDEMPOTENCY_KEY_REUSED`. O banco também garante uma sessão `EM_ANDAMENTO` por usuário.

A sessão referencia uma ficha/dia em conjunto ou nenhum dos dois. Um exercício planejado precisa pertencer ao dia informado. Variações e exercícios são validados quanto à propriedade no momento da gravação.

O histórico preserva nome do exercício/variação, equipamento, músculos, instruções, MET, peso do usuário e prescrições que existiam no momento do treino. Séries executadas preservam carga, repetições, descanso, duração, distância, RPE, RIR e horário de conclusão.

Estimativa de energia:

`kcal = MET × 3,5 × peso_kg × duração_segundos ÷ 12.000`

O peso é o último peso registrado quando a sessão é criada. A estimativa só é calculada quando existe MET validado e peso; valores desconhecidos permanecem nulos (não são substituídos por zero).

## Contrato ilustrativo de sincronização

```json
{
  "id": "uuid-da-sessao",
  "workoutId": "uuid-da-ficha",
  "workoutDayId": "uuid-do-dia",
  "timeZone": "America/Sao_Paulo",
  "startedAt": "2026-12-23T12:00:00Z",
  "notes": "Treino concluído offline",
  "exercises": [
    {
      "id": "uuid-do-exercicio-executado",
      "workoutExerciseId": "uuid-do-exercicio-na-ficha",
      "variationId": "uuid-da-variacao",
      "order": 1,
      "startedAt": "2026-12-23T12:02:00Z",
      "finishedAt": "2026-12-23T12:12:00Z",
      "sets": [
        {
          "id": "uuid-da-serie",
          "order": 1,
          "type": "NORMAL",
          "reps": 10,
          "loadKg": 40.0,
          "restSeconds": 90,
          "completedAt": "2026-12-23T12:05:00Z"
        }
      ]
    }
  ]
}
```

Se a sessão não foi iniciada a partir de uma ficha, envie `workoutId` e `workoutDayId` como `null), e omita `workoutExerciseId` nos exercícios executados.

## Limites conhecidos

O contrato atual é um snapshot completo por sessão: não mescla incrementalmente novos eventos em uma sessão já sincronizada; um payload alterado com o mesmo ID é recusado. Upload/gestão de mídias, analytics de evolução e sincronização incremental continuam como próximos incrementos, não devem ser presumidos disponíveis. Sessões concluídas continuam snapshots imutáveis; editar a ficha não reescreve exercícios/séries já executados.
