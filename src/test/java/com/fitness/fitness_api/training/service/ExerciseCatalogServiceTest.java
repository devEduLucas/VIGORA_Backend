package com.fitness.fitness_api.training.service;

import com.fitness.fitness_api.shared.api.ApiException;
import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import com.fitness.fitness_api.training.repository.ExerciseCatalogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ExerciseCatalogServiceTest {

    @Mock private ExerciseCatalogRepository repository;
    @InjectMocks private ExerciseCatalogService service;

    @Test
    void rejectsDuplicateMuscleGroupsBeforePersistingAVariation() {
        UUID user = UUID.randomUUID();
        UUID exercise = UUID.randomUUID();
        UUID equipment = UUID.randomUUID();
        UUID muscle = UUID.randomUUID();
        when(repository.exerciseVisible(user, exercise)).thenReturn(true);
        when(repository.equipmentActive(equipment)).thenReturn(true);

        CreateVariationRequest request = new CreateVariationRequest(
            "Custom variation", "custom-variation", null, null, "INICIANTE", equipment,
            List.of(
                new MuscleInput(muscle, "PRIMARIO", 1, 4),
                new MuscleInput(muscle, "SECUNDARIO", 2, 2)
            ),
            List.of()
        );

        ApiException exception = assertThrows(ApiException.class,
            () -> service.createVariation(user, exercise, request));

        assertEquals("DUPLICATE_MUSCLE_GROUP", exception.getCode());
        verify(repository, never()).createVariation(any(), any(), any(), any());
    }

    @Test
    void refusesToUpdateOfficialOrAnotherUsersExercise() {
        UUID user = UUID.randomUUID();
        UUID exercise = UUID.randomUUID();
        when(repository.updatePrivateExercise(eq(user), eq(exercise), any())).thenReturn(false);

        ApiException exception = assertThrows(ApiException.class, () ->
            service.update(user, exercise, new UpdateExerciseRequest(
                "Attempted change", "attempted-change", null, "FORCA", "INICIANTE"
            )));

        assertEquals("EXERCISE_NOT_FOUND", exception.getCode());
        verify(repository).updatePrivateExercise(eq(user), eq(exercise), any());
    }

    @Test
    void mapsPrivateExerciseSlugCollisionToConflict() {
        UUID user = UUID.randomUUID();
        UUID exercise = UUID.randomUUID();
        when(repository.updatePrivateExercise(eq(user), eq(exercise), any()))
            .thenThrow(new DataIntegrityViolationException("duplicate slug"));

        ApiException exception = assertThrows(ApiException.class, () ->
            service.update(user, exercise, new UpdateExerciseRequest(
                "Duplicate", "taken-slug", null, "FORCA", "INICIANTE"
            )));

        assertEquals("EXERCISE_SLUG_ALREADY_EXISTS", exception.getCode());
        assertEquals(409, exception.getStatus().value());
    }

    @Test
    void softDeleteDoesNotAllowChangingAnotherUsersVariation() {
        UUID user = UUID.randomUUID();
        UUID exercise = UUID.randomUUID();
        UUID variation = UUID.randomUUID();
        when(repository.softDeletePrivateVariation(user, exercise, variation)).thenReturn(false);

        ApiException exception = assertThrows(ApiException.class,
            () -> service.deleteVariation(user, exercise, variation));

        assertEquals("VARIATION_NOT_FOUND", exception.getCode());
    }
}
