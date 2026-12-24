package com.fitness.fitness_api;

import com.fitness.fitness_api.nutrition.dto.NutritionDtos.GoalRequest;
import com.fitness.fitness_api.nutrition.exception.GoalPeriodOverlapException;
import com.fitness.fitness_api.nutrition.repository.NutritionGoalRepository;
import com.fitness.fitness_api.shared.api.ApiException;
import com.fitness.fitness_api.training.dto.TrainingDtos.SessionExerciseInput;
import com.fitness.fitness_api.training.dto.TrainingDtos.SessionSyncRequest;
import com.fitness.fitness_api.training.service.TrainingSessionService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class BusinessRuleConcurrencyIntegrationTest {

    @Autowired private TrainingSessionService sessions;
    @Autowired private NutritionGoalRepository goals;
    @Autowired private JdbcTemplate jdbc;

    @Test
    void concurrentSessionStartsForOneUserAllowExactlyOneActiveSession() throws Exception {
        UUID userId = createUser("session-race");
        UUID variationId = UUID.fromString(jdbc.queryForObject("""
            SELECT BIN_TO_UUID(id) FROM variacoes_exercicios
            WHERE proprietario_usuario_id IS NULL AND status='ATIVO' AND excluido_em IS NULL
            ORDER BY nome LIMIT 1
            """, String.class));

        SessionSyncRequest first = sessionRequest(userId, variationId);
        SessionSyncRequest second = sessionRequest(userId, variationId);

        try {
            List<String> outcomes = runTogether(
                () -> syncOutcome(userId, first),
                () -> syncOutcome(userId, second)
            );

            assertEquals(1, outcomes.stream().filter("SUCCESS"::equals).count());
            assertEquals(1, outcomes.stream().filter("ACTIVE_SESSION_EXISTS"::equals).count());
            Integer activeSessions = jdbc.queryForObject("""
                SELECT COUNT(*) FROM sessoes_treino
                WHERE usuario_id=UUID_TO_BIN(?) AND status='EM_ANDAMENTO'
                """, Integer.class, userId.toString());
            assertEquals(1, activeSessions);
        } finally {
            jdbc.update("DELETE FROM usuarios WHERE id=UUID_TO_BIN(?)", userId.toString());
        }
    }

    @Test
    void concurrentOverlappingNutritionGoalsAllowExactlyOneCommit() throws Exception {
        UUID userId = createUser("goal-race");
        LocalDate start = LocalDate.of(2027, 1, 1);
        GoalRequest first = goalRequest(start);
        GoalRequest second = goalRequest(start);

        try {
            List<String> outcomes = runTogether(
                () -> goalOutcome(userId, first),
                () -> goalOutcome(userId, second)
            );

            assertEquals(1, outcomes.stream().filter("SUCCESS"::equals).count());
            assertEquals(1, outcomes.stream().filter("GOAL_PERIOD_OVERLAP"::equals).count());
            Integer goalCount = jdbc.queryForObject("""
                SELECT COUNT(*) FROM metas_nutricionais WHERE usuario_id=UUID_TO_BIN(?)
                """, Integer.class, userId.toString());
            assertEquals(1, goalCount);
        } finally {
            jdbc.update("DELETE FROM usuarios WHERE id=UUID_TO_BIN(?)", userId.toString());
        }
    }

    private String syncOutcome(UUID userId, SessionSyncRequest request) {
        try {
            sessions.sync(userId, request);
            return "SUCCESS";
        } catch (ApiException exception) {
            return exception.getCode();
        }
    }

    private String goalOutcome(UUID userId, GoalRequest request) {
        try {
            goals.create(userId, request);
            return "SUCCESS";
        } catch (GoalPeriodOverlapException exception) {
            return "GOAL_PERIOD_OVERLAP";
        }
    }

    private List<String> runTogether(
            java.util.concurrent.Callable<String> first,
            java.util.concurrent.Callable<String> second) throws Exception {
        ExecutorService executor = Executors.newFixedThreadPool(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<String> firstResult = executor.submit(() -> {
                start.await();
                return first.call();
            });
            Future<String> secondResult = executor.submit(() -> {
                start.await();
                return second.call();
            });
            start.countDown();
            return List.of(
                firstResult.get(15, TimeUnit.SECONDS),
                secondResult.get(15, TimeUnit.SECONDS)
            );
        } finally {
            executor.shutdownNow();
            assertTrue(executor.awaitTermination(5, TimeUnit.SECONDS));
        }
    }

    private SessionSyncRequest sessionRequest(UUID userId, UUID variationId) {
        return new SessionSyncRequest(
            UUID.randomUUID(), null, null, "America/Sao_Paulo",
            Instant.now().minusSeconds(5), "Concurrent session creation",
            List.of(new SessionExerciseInput(
                UUID.randomUUID(), null, variationId, 1, null, null, null, List.of()
            ))
        );
    }

    private GoalRequest goalRequest(LocalDate startsOn) {
        return new GoalRequest(
            new BigDecimal("2000"), new BigDecimal("140"), new BigDecimal("220"),
            new BigDecimal("70"), new BigDecimal("25"), startsOn, null, "USUARIO", null
        );
    }

    private UUID createUser(String prefix) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO usuarios (
                id, nome_completo, email, senha_hash, status, email_verificado_em
            )
            VALUES (UUID_TO_BIN(?), 'Concurrency Integration User', ?, 'integration-test-hash',
                    'ATIVO', CURRENT_TIMESTAMP(6))
            """, id.toString(), prefix + "-" + id + "@vigora.invalid");
        return id;
    }
}
