package com.fitness.fitness_api.training.service;

import com.fitness.fitness_api.shared.api.ApiException;
import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import com.fitness.fitness_api.training.repository.WorkoutRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class WorkoutServiceTest {

    @Mock private WorkoutRepository repository;
    @InjectMocks private WorkoutService service;

    @Test
    void rejectsDuplicatePrescriptionOrderBeforeQueryingTheWorkout() {
        UUID user = UUID.randomUUID();
        UUID day = UUID.randomUUID();
        UUID variation = UUID.randomUUID();
        AddWorkoutExerciseRequest request = new AddWorkoutExerciseRequest(
            variation, 60, null,
            List.of(
                new PrescriptionInput(1, 8, 10, null, 60, null, null, null, null),
                new PrescriptionInput(1, 6, 8, null, 60, null, null, null, null)
            )
        );

        ApiException exception = assertThrows(ApiException.class,
            () -> service.addExercise(user, day, request));

        assertEquals("DUPLICATE_PRESCRIPTION_ORDER", exception.getCode());
        verifyNoInteractions(repository);
    }

    @Test
    void rejectsInvalidRepetitionRangeBeforePersistence() {
        UUID user = UUID.randomUUID();
        UUID day = UUID.randomUUID();
        AddWorkoutExerciseRequest request = new AddWorkoutExerciseRequest(
            UUID.randomUUID(), 60, null,
            List.of(new PrescriptionInput(1, 12, 8, null, 60, null, null, null, null))
        );

        ApiException exception = assertThrows(ApiException.class,
            () -> service.addExercise(user, day, request));

        assertEquals("INVALID_REPETITION_RANGE", exception.getCode());
        verifyNoInteractions(repository);
    }

    @Test
    void rejectsDuplicateIdsInDayReorderingBeforeCallingRepository() {
        UUID user = UUID.randomUUID();
        UUID workout = UUID.randomUUID();
        UUID day = UUID.randomUUID();
        when(repository.ownsWorkout(user, workout)).thenReturn(true);

        ApiException exception = assertThrows(ApiException.class, () ->
            service.reorderDays(user, workout, new ReorderItemsRequest(List.of(day, day))));

        assertEquals("INVALID_DAY_ORDER", exception.getCode());
        verify(repository, never()).reorderDays(any(), any(), any());
    }

    @Test
    void returnsNotFoundWhenUpdatingAnotherUsersDay() {
        UUID user = UUID.randomUUID();
        UUID day = UUID.randomUUID();
        when(repository.updateDay(user, day, new UpdateDayRequest("Attempt", null))).thenReturn(null);

        ApiException exception = assertThrows(ApiException.class, () ->
            service.updateDay(user, day, new UpdateDayRequest("Attempt", null)));

        assertEquals("WORKOUT_DAY_NOT_FOUND", exception.getCode());
    }

    @Test
    void hidesAnotherUsersPlannedExerciseDuringUpdate() {
        UUID user = UUID.randomUUID();
        UUID exercise = UUID.randomUUID();
        when(repository.workoutIdForExercise(exercise, user)).thenReturn(null);

        ApiException exception = assertThrows(ApiException.class, () ->
            service.updateWorkoutExercise(user, exercise, new UpdateWorkoutExerciseRequest(
                UUID.randomUUID(), 60, null,
                List.of(new PrescriptionInput(1, 8, 10, null, 60, null, null, null, null))
            )));

        assertEquals("WORKOUT_EXERCISE_NOT_FOUND", exception.getCode());
        verify(repository, never()).updateWorkoutExercise(any(), any(), any());
    }
}
