package com.fitness.fitness_api.identity.repository;

import com.fitness.fitness_api.identity.service.AccountService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import java.util.Map;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class AccountDeletionIntegrationTest {

    @Autowired private AccountService accountService;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    @Transactional
    void accountDeletionRemovesOwnedDataAndKeepsUnlinkedOperationalAudit() {
        UUID userId = createVerifiedUser();
        UUID workoutId = UUID.randomUUID();
        UUID dayId = UUID.randomUUID();
        UUID plannedExerciseId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        UUID privateExerciseId = UUID.randomUUID();
        UUID privateVariationId = UUID.randomUUID();
        UUID privateFoodId = UUID.randomUUID();
        UUID mealId = UUID.randomUUID();

        UUID officialVariationId = UUID.fromString(jdbc.queryForObject("""
            SELECT BIN_TO_UUID(id) FROM variacoes_exercicios
            WHERE proprietario_usuario_id IS NULL AND status='ATIVO' AND excluido_em IS NULL
            ORDER BY nome LIMIT 1
            """, String.class));
        UUID equipmentId = UUID.fromString(jdbc.queryForObject("""
            SELECT BIN_TO_UUID(id) FROM equipamentos WHERE ativo=TRUE ORDER BY nome LIMIT 1
            """, String.class));

        insertPersonalData(userId);
        insertWorkoutAndSession(userId, workoutId, dayId, plannedExerciseId, sessionId, officialVariationId);
        insertPrivateExercise(userId, privateExerciseId, privateVariationId, equipmentId);
        insertFoodAndMeal(userId, privateFoodId, mealId);

        int officialCatalogBefore = jdbc.queryForObject("""
            SELECT COUNT(*) FROM variacoes_exercicios
            WHERE id=UUID_TO_BIN(?) AND proprietario_usuario_id IS NULL
            """, Integer.class, officialVariationId.toString());
        assertEquals(1, officialCatalogBefore);

        accountService.delete(userId, "SenhaForte123!");

        assertEquals(0, count("usuarios", "id", userId));
        assertEquals(0, count("perfis", "usuario_id", userId));
        assertEquals(0, count("medidas_corporais", "usuario_id", userId));
        assertEquals(0, count("objetivos_usuario", "usuario_id", userId));
        assertEquals(0, count("restricoes_alimentares", "usuario_id", userId));
        assertEquals(0, count("consentimentos_usuario", "usuario_id", userId));
        assertEquals(0, count("refresh_tokens", "usuario_id", userId));
        assertEquals(0, count("password_reset_tokens", "usuario_id", userId));
        assertEquals(0, count("email_verification_tokens", "usuario_id", userId));
        assertEquals(0, count("solicitacoes_exportacao_dados", "usuario_id", userId));

        assertEquals(0, count("fichas_treino", "id", workoutId));
        assertEquals(0, count("dias_treino", "id", dayId));
        assertEquals(0, count("exercicios_treino", "id", plannedExerciseId));
        assertEquals(0, count("sessoes_treino", "id", sessionId));
        assertEquals(0, count("exercicios", "id", privateExerciseId));
        assertEquals(0, count("variacoes_exercicios", "id", privateVariationId));
        assertEquals(0, count("alimentos", "id", privateFoodId));
        assertEquals(0, count("refeicoes", "id", mealId));

        Integer retainedAudit = jdbc.queryForObject("""
            SELECT COUNT(*) FROM solicitacoes_exclusao_conta
            WHERE usuario_id IS NULL AND status='CONCLUIDA'
            """, Integer.class);
        assertEquals(1, retainedAudit);

        Integer officialCatalogAfter = jdbc.queryForObject("""
            SELECT COUNT(*) FROM variacoes_exercicios
            WHERE id=UUID_TO_BIN(?) AND proprietario_usuario_id IS NULL
            """, Integer.class, officialVariationId.toString());
        assertEquals(1, officialCatalogAfter);
    }

    @Test
    @Transactional
    void accountExportIncludesOwnedRecordsButNeverExportsPasswordOrAuthenticationTokens() {
        UUID userId = createVerifiedUser();
        UUID workoutId = UUID.randomUUID();
        UUID dayId = UUID.randomUUID();
        UUID plannedExerciseId = UUID.randomUUID();
        UUID sessionId = UUID.randomUUID();
        UUID privateExerciseId = UUID.randomUUID();
        UUID privateVariationId = UUID.randomUUID();
        UUID privateFoodId = UUID.randomUUID();
        UUID mealId = UUID.randomUUID();

        UUID officialVariationId = UUID.fromString(jdbc.queryForObject("""
            SELECT BIN_TO_UUID(id) FROM variacoes_exercicios
            WHERE proprietario_usuario_id IS NULL AND status='ATIVO' AND excluido_em IS NULL
            ORDER BY nome LIMIT 1
            """, String.class));
        UUID equipmentId = UUID.fromString(jdbc.queryForObject("""
            SELECT BIN_TO_UUID(id) FROM equipamentos WHERE ativo=TRUE ORDER BY nome LIMIT 1
            """, String.class));

        insertPersonalData(userId);
        insertWorkoutAndSession(userId, workoutId, dayId, plannedExerciseId, sessionId, officialVariationId);
        insertPrivateExercise(userId, privateExerciseId, privateVariationId, equipmentId);
        insertFoodAndMeal(userId, privateFoodId, mealId);

        Map<String, Object> exported = accountService.export(userId);

        assertEquals("1.0", exported.get("formatVersion"));
        assertEquals(1, ((List<?>) exported.get("user")).size());
        assertEquals(1, ((List<?>) exported.get("bodyMeasurements")).size());
        assertEquals(1, ((List<?>) exported.get("workouts")).size());
        assertEquals(1, ((List<?>) exported.get("trainingSessions")).size());
        assertEquals(1, ((List<?>) exported.get("privateExercises")).size());
        assertEquals(1, ((List<?>) exported.get("privateVariations")).size());
        assertEquals(1, ((List<?>) exported.get("privateFoods")).size());
        assertEquals(1, ((List<?>) exported.get("meals")).size());
        assertEquals(1, ((List<?>) exported.get("mealItems")).size());

        @SuppressWarnings("unchecked")
        Map<String, Object> user = (Map<String, Object>) ((List<?>) exported.get("user")).getFirst();
        assertFalse(user.containsKey("senha_hash"));
        assertFalse(exported.containsKey("refreshTokens"));
        assertFalse(exported.containsKey("passwordResetTokens"));
        assertFalse(exported.containsKey("emailVerificationTokens"));
    }

    @Test
    @Transactional
    void accountDeletionRejectsWrongPasswordWithoutMutatingAnyData() {
        UUID userId = createVerifiedUser();

        assertThrows(RuntimeException.class,
            () -> accountService.delete(userId, "SenhaIncorreta123!"));

        assertEquals(1, count("usuarios", "id", userId));
        assertEquals(0, count("solicitacoes_exclusao_conta", "usuario_id", userId));
    }

    @Test
    @Transactional
    void repeatedAccountDeletionDoesNotCreateDuplicateOperationalAuditRecords() {
        UUID userId = createVerifiedUser();
        Integer auditBefore = jdbc.queryForObject(
            "SELECT COUNT(*) FROM solicitacoes_exclusao_conta", Integer.class);

        accountService.delete(userId, "SenhaForte123!");

        RuntimeException secondAttempt = assertThrows(RuntimeException.class,
            () -> accountService.delete(userId, "SenhaForte123!"));
        assertTrue(secondAttempt.getMessage() != null
            || secondAttempt instanceof com.fitness.fitness_api.shared.api.ApiException);

        Integer auditAfter = jdbc.queryForObject(
            "SELECT COUNT(*) FROM solicitacoes_exclusao_conta", Integer.class);
        assertEquals(auditBefore + 1, auditAfter);
        assertEquals(0, count("usuarios", "id", userId));
    }

    private UUID createVerifiedUser() {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO usuarios (
                id, nome_completo, email, senha_hash, status, email_verificado_em
            )
            VALUES (UUID_TO_BIN(?), 'Account Deletion Test', ?, ?, 'ATIVO', CURRENT_TIMESTAMP(6))
            """, id.toString(), "account-deletion-" + id + "@vigora.invalid",
            passwordEncoder.encode("SenhaForte123!"));
        return id;
    }

    private void insertPersonalData(UUID userId) {
        jdbc.update("INSERT INTO perfis (usuario_id, altura_cm) VALUES (UUID_TO_BIN(?), 175.00)",
            userId.toString());
        jdbc.update("""
            INSERT INTO medidas_corporais (id, usuario_id, medido_em, peso_kg)
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), ?, 75.00)
            """, UUID.randomUUID().toString(), userId.toString(), java.sql.Timestamp.from(Instant.now()));
        jdbc.update("""
            INSERT INTO objetivos_usuario (id, usuario_id, categoria, tipo_objetivo, inicio_em)
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), 'GERAL', 'CONSISTENCIA', ?)
            """, UUID.randomUUID().toString(), userId.toString(), LocalDate.now());
        jdbc.update("""
            INSERT INTO restricoes_alimentares (id, usuario_id, tipo, descricao)
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), 'PREFERENCIA', 'Sem lactose')
            """, UUID.randomUUID().toString(), userId.toString());
        jdbc.update("""
            INSERT INTO consentimentos_usuario (
                id, usuario_id, tipo_consentimento, versao_termo, finalidade, aceito, aceito_em
            )
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), 'PRIVACIDADE', '1.0', 'Teste de exclusão', TRUE, CURRENT_TIMESTAMP(6))
            """, UUID.randomUUID().toString(), userId.toString());
        jdbc.update("""
            INSERT INTO solicitacoes_exportacao_dados (id, usuario_id, status)
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), 'CONCLUIDA')
            """, UUID.randomUUID().toString(), userId.toString());
        jdbc.update("""
            INSERT INTO refresh_tokens (id, usuario_id, hash_token, familia_id, expira_em)
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), ?, UUID_TO_BIN(?), DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 1 DAY))
            """, UUID.randomUUID().toString(), userId.toString(),
            UUID.randomUUID().toString().replace("-", "").repeat(2).substring(0,64),
            UUID.randomUUID().toString());
        jdbc.update("""
            INSERT INTO password_reset_tokens (id, usuario_id, hash_token, expira_em)
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), ?, DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 1 DAY))
            """, UUID.randomUUID().toString(), userId.toString(),
            UUID.randomUUID().toString().replace("-", "").repeat(2).substring(0,64));
        jdbc.update("""
            INSERT INTO email_verification_tokens (id, usuario_id, hash_token, expira_em, utilizado_em)
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), ?, DATE_ADD(UTC_TIMESTAMP(6), INTERVAL 1 DAY), UTC_TIMESTAMP(6))
            """, UUID.randomUUID().toString(), userId.toString(),
            UUID.randomUUID().toString().replace("-", "").repeat(2).substring(0,64));
        jdbc.update("""
            INSERT INTO metas_nutricionais (id, usuario_id, calorias_kcal, origem, vigencia_inicio)
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), 2000, 'USUARIO', ?)
            """, UUID.randomUUID().toString(), userId.toString(), LocalDate.now());
    }

    private void insertWorkoutAndSession(
            UUID userId, UUID workoutId, UUID dayId, UUID exerciseId, UUID sessionId, UUID variationId) {
        jdbc.update("""
            INSERT INTO fichas_treino (id, usuario_id, nome, ativa, versao)
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), 'Deletion workout', TRUE, 1)
            """, workoutId.toString(), userId.toString());
        jdbc.update("""
            INSERT INTO dias_treino (id, ficha_treino_id, nome, ordem)
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), 'Day 1', 1)
            """, dayId.toString(), workoutId.toString());
        jdbc.update("""
            INSERT INTO exercicios_treino (id, dia_treino_id, variacao_exercicio_id, ordem)
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), UUID_TO_BIN(?), 1)
            """, exerciseId.toString(), dayId.toString(), variationId.toString());
        jdbc.update("""
            INSERT INTO sessoes_treino (
                id, usuario_id, ficha_treino_id, dia_treino_id, nome_ficha_snapshot,
                nome_dia_snapshot, fuso_horario_snapshot, status, iniciada_em
            )
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), UUID_TO_BIN(?), UUID_TO_BIN(?),
                    'Deletion workout', 'Day 1', 'America/Sao_Paulo', 'EM_ANDAMENTO', UTC_TIMESTAMP(6))
            """, sessionId.toString(), userId.toString(), workoutId.toString(), dayId.toString());
    }

    private void insertPrivateExercise(
            UUID userId, UUID exerciseId, UUID variationId, UUID equipmentId) {
        jdbc.update("""
            INSERT INTO exercicios (
                id, proprietario_usuario_id, nome, slug, categoria, status
            )
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), 'Private deletion exercise', ?, 'FORCA', 'ATIVO')
            """, exerciseId.toString(), userId.toString(), "private-deletion-" + exerciseId);
        jdbc.update("""
            INSERT INTO variacoes_exercicios (
                id, exercicio_id, proprietario_usuario_id, nome, slug,
                equipamento_principal_id, status
            )
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), UUID_TO_BIN(?), 'Private deletion variation', ?,
                    UUID_TO_BIN(?), 'ATIVO')
            """, variationId.toString(), exerciseId.toString(), userId.toString(),
            "private-variation-" + variationId, equipmentId.toString());
    }

    private void insertFoodAndMeal(UUID userId, UUID foodId, UUID mealId) {
        jdbc.update("""
            INSERT INTO alimentos (id, proprietario_usuario_id, nome, base_medida, status)
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), 'Private deletion food', 'G', 'ATIVO')
            """, foodId.toString(), userId.toString());
        jdbc.update("""
            INSERT INTO refeicoes (
                id, usuario_id, nome, tipo, consumida_em, fuso_horario_snapshot
            )
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), 'Deletion meal', 'ALMOCO',
                    UTC_TIMESTAMP(6), 'America/Sao_Paulo')
            """, mealId.toString(), userId.toString());
        jdbc.update("""
            INSERT INTO itens_refeicao (
                id, refeicao_id, alimento_id, nome_alimento_snapshot,
                quantidade_informada, unidade_informada, calorias_kcal_snapshot,
                proteinas_g_snapshot, carboidratos_g_snapshot, gorduras_g_snapshot, fibras_g_snapshot
            )
            VALUES (UUID_TO_BIN(?), UUID_TO_BIN(?), UUID_TO_BIN(?), 'Private deletion food',
                    100, 'G', 100, 5, 20, 2, 1)
            """, UUID.randomUUID().toString(), mealId.toString(), foodId.toString());
    }

    private int count(String table, String idColumn, UUID id) {
        return jdbc.queryForObject(
            "SELECT COUNT(*) FROM " + table + " WHERE " + idColumn + " = UUID_TO_BIN(?)",
            Integer.class, id.toString());
    }
}
