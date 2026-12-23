# VIGORA — Database baseline

This directory contains the DBML diagram for the initial relational model. Executable schema is under src/main/resources/db/migration; SQL migrations are the source of truth.

## Baseline

| Migration | Responsibility |
|---|---|
| V1__identity_and_user_profile.sql | Users, profiles, roles, refresh/reset tokens, consent, goals, measurements and account requests |
| V2__exercise_catalog.sql | Muscle groups, equipment, exercises, variations and media |
| V3__workouts_and_sessions.sql | Workout plans, prescriptions, sessions and recorded sets |
| V4__nutrition_catalog_and_tracking.sql | Nutrition sources, foods, nutrients, portions, goals, meals and food snapshots |
| V5__seed_nutrients_and_sources.sql | Core nutrient definitions and TACO source metadata |
| V6__seed_training_catalog.sql | 16 muscle groups, 27 equipment records, 20 exercise families and 38 exercise variations |
| V7__seed_auxiliary_equipment.sql | Accessory/equipment links for exercise variations |

The baseline contains 35 relational tables. It uses BINARY(16) UUIDs with UUID_TO_BIN(uuid) without byte swapping. Java UUID conversion must use the same representation consistently.

## Important modeling rules

- Official catalog records use a reserved zero UUID only in generated ownership-scope columns. A real user ID must never be the zero UUID.
- An exercise and its variation have separate ownership. A user may create a private variation for an official exercise.
- A workout plan and an executed session reference a specific exercise variation.
- Session and meal items preserve snapshots so future catalog edits cannot rewrite history.
- The database enforces at most one in-progress workout session per user through a generated-column unique index. The application service must still provide a useful conflict response.
- User-account deletion must be orchestrated in one transaction. Delete the user's sessions first, then workout plans, then user-owned variations, then user-owned exercises, and only then the user row. This order satisfies the restrictive exercise-to-variation FK while snapshots protect historical integrity during normal operation. The final retention/anonymization policy must be implemented and tested in the identity module.
- Goal-period overlap and cross-table ownership rules require service-level validation with transaction/locking; a controller-only check is insufficient.
- Equipment accessories are distinct from the main equipment and are linked through variacao_equipamentos_auxiliares.

## Local validation

Use MySQL 8.4 LTS. Apply migrations in version order to an empty database. The GitHub Actions workflow .github/workflows/database-migrations.yml runs the migration set on a MySQL 8.4 service, verifies seed counts and checks key constraints/ownership rules.

The workflow executes SQL directly against MySQL to validate DDL, FKs, constraints and seed data. The application-level Flyway integration is configured in application.yaml; application startup will be tested again with the datasource locally/CI.

Do not edit a migration after it has been applied to a shared or persistent environment. Before the first shared baseline, corrections may be made directly to these initial migration files. After that point, create a new Flyway version.
