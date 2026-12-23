package com.fitness.fitness_api.nutrition.repository;

import com.fitness.fitness_api.nutrition.dto.NutritionDtos.Goal;
import com.fitness.fitness_api.nutrition.dto.NutritionDtos.GoalRequest;
import com.fitness.fitness_api.nutrition.exception.GoalPeriodOverlapException;
import com.fitness.fitness_api.nutrition.exception.InvalidGoalPeriodException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class NutritionGoalLifecycleIntegrationTest {

    @Autowired private NutritionGoalRepository goals;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @Transactional
    void userCanUpdateAndEndOwnGoalWithoutOverlappingAnotherUsersOrPeriods() {
        UUID owner = createUser("goal-owner");
        UUID other = createUser("goal-other");

        GoalRequest initial = request("2000", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31));
        UUID firstId = goals.create(owner, initial);
        assertTrue(goals.find(other, firstId).isEmpty());
        assertFalse(goals.update(other, firstId,
            request("1500", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))));

        assertTrue(goals.update(owner, firstId,
            request("2100", LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))));
        Goal updated = goals.find(owner, firstId).orElseThrow();
        assertEquals(new BigDecimal("2100.00"), updated.caloriesKcal());

        UUID secondId = goals.create(owner,
            request("2300", LocalDate.of(2027, 1, 1), null));
        assertThrows(GoalPeriodOverlapException.class, () ->
            goals.update(owner, firstId,
                request("1900", LocalDate.of(2026, 12, 1), LocalDate.of(2027, 1, 2))));

        assertTrue(goals.close(owner, firstId, LocalDate.of(2026, 12, 20)));
        assertEquals(LocalDate.of(2026, 12, 20), goals.find(owner, firstId).orElseThrow().endsOn());
        assertTrue(goals.current(owner, LocalDate.of(2026, 12, 20)).isPresent());
        assertTrue(goals.current(owner, LocalDate.of(2026, 12, 21)).isEmpty());
        assertEquals(secondId, goals.current(owner, LocalDate.of(2027, 1, 1)).orElseThrow().id());

        assertFalse(goals.close(other, firstId, LocalDate.of(2026, 12, 20)));
        assertThrows(InvalidGoalPeriodException.class,
            () -> goals.close(owner, secondId, LocalDate.of(2026, 12, 31)));
    }

    private GoalRequest request(String calories, LocalDate start, LocalDate end) {
        return new GoalRequest(
            new BigDecimal(calories), new BigDecimal("140"), new BigDecimal("220"),
            new BigDecimal("70"), new BigDecimal("25"), start, end, "USUARIO", null);
    }

    private UUID createUser(String prefix) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO usuarios (id, nome_completo, email, senha_hash, status)
            VALUES (UUID_TO_BIN(?), 'Nutrition Goal Test', ?, 'integration-test-hash', 'ATIVO')
            """, id.toString(), prefix + "-" + id + "@vigora.invalid");
        return id;
    }
}
