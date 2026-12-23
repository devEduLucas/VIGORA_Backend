package com.fitness.fitness_api.nutrition.service;

import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import com.fitness.fitness_api.nutrition.repository.FoodCatalogRepository;
import com.fitness.fitness_api.nutrition.repository.MealRepository;
import com.fitness.fitness_api.nutrition.repository.NutritionGoalRepository;
import com.fitness.fitness_api.nutrition.exception.GoalPeriodOverlapException;
import com.fitness.fitness_api.shared.api.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NutritionEditingServiceTest {

    @Mock private FoodCatalogRepository foods;
    @Mock private MealRepository meals;
    @Mock private NutritionGoalRepository goals;
    @InjectMocks private NutritionService service;

    @Test
    void rejectsGoalWithNoNutritionalTargets() {
        GoalRequest request = new GoalRequest(null, null, null, null, null,
            LocalDate.of(2026, 12, 23), null, "USUARIO", null);

        ApiException exception = assertThrows(ApiException.class,
            () -> service.createGoal(UUID.randomUUID(), request));

        assertEquals("EMPTY_GOAL", exception.getCode());
        verifyNoInteractions(goals);
    }

    @Test
    void rejectsGoalEndBeforeItsStart() {
        GoalRequest request = new GoalRequest(new BigDecimal("2000"), null, null, null, null,
            LocalDate.of(2026, 12, 23), LocalDate.of(2026, 12, 22), "USUARIO", null);

        ApiException exception = assertThrows(ApiException.class,
            () -> service.createGoal(UUID.randomUUID(), request));

        assertEquals("INVALID_GOAL_PERIOD", exception.getCode());
        verifyNoInteractions(goals);
    }

    @Test
    void mapsOverlappingGoalUpdateToConflict() {
        UUID user = UUID.randomUUID();
        UUID goalId = UUID.randomUUID();
        when(goals.update(user, goalId, validGoal())).thenThrow(
            new GoalPeriodOverlapException("overlap"));

        ApiException exception = assertThrows(ApiException.class,
            () -> service.updateGoal(user, goalId, validGoal()));

        assertEquals("GOAL_PERIOD_OVERLAP", exception.getCode());
        assertEquals(409, exception.getStatus().value());
    }

    @Test
    void refusesToEndGoalBeforeItsStartingDate() {
        UUID user = UUID.randomUUID();
        UUID goalId = UUID.randomUUID();
        Goal existing = new Goal(goalId, new BigDecimal("2000"), null, null, null, null,
            "USUARIO", LocalDate.of(2026, 12, 23), null, null);
        when(goals.find(user, goalId)).thenReturn(Optional.of(existing));

        ApiException exception = assertThrows(ApiException.class, () ->
            service.endGoal(user, goalId, new GoalEndRequest(LocalDate.of(2026, 12, 22))));

        assertEquals("INVALID_GOAL_PERIOD", exception.getCode());
        verify(goals, never()).close(any(), any(), any());
    }

    @Test
    void hidesGoalOwnedByAnotherUserDuringUpdateAndClose() {
        UUID user = UUID.randomUUID();
        UUID goalId = UUID.randomUUID();
        when(goals.update(user, goalId, validGoal())).thenReturn(false);
        when(goals.find(user, goalId)).thenReturn(Optional.empty());

        ApiException updateException = assertThrows(ApiException.class,
            () -> service.updateGoal(user, goalId, validGoal()));
        ApiException closeException = assertThrows(ApiException.class,
            () -> service.endGoal(user, goalId, new GoalEndRequest(LocalDate.of(2026, 12, 31))));

        assertEquals("GOAL_NOT_FOUND", updateException.getCode());
        assertEquals("GOAL_NOT_FOUND", closeException.getCode());
        verify(goals, never()).close(any(), any(), any());
    }

    private GoalRequest validGoal() {
        return new GoalRequest(new BigDecimal("2000"), new BigDecimal("140"),
            new BigDecimal("220"), new BigDecimal("70"), new BigDecimal("25"),
            LocalDate.of(2026, 12, 23), LocalDate.of(2026, 12, 31), "USUARIO", null);
    }
}
