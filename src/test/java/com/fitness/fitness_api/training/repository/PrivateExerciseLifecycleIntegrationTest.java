package com.fitness.fitness_api.training.repository;

import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class PrivateExerciseLifecycleIntegrationTest {

    @Autowired private ExerciseCatalogRepository exercises;
    @Autowired private WorkoutRepository workouts;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @Transactional
    void privateExerciseAndVariationAreOwnerScopedAndSoftDeletePreservesWorkoutReferences() {
        UUID owner = createUser("exercise-owner");
        UUID other = createUser("exercise-other");
        UUID equipment = jdbc.queryForObject(
            "SELECT id FROM equipamentos WHERE ativo = TRUE ORDER BY codigo LIMIT 1",
            (rs, row) -> uuidFromBytes(rs.getBytes(1)));

        UUID exerciseId = UUID.randomUUID();
        exercises.createExercise(owner, exerciseId,
            new CreateExerciseRequest("Private Romanian Deadlift", "private-rdl", "Private notes", "FORCA", "INTERMEDIARIO"));

        UUID variationId = UUID.randomUUID();
        exercises.createVariation(owner, exerciseId, variationId,
            new CreateVariationRequest("Dumbbell Romanian Deadlift", "dumbbell-rdl", null,
                "Keep a neutral spine", "INTERMEDIARIO", equipment, List.of(), List.of()));

        UpdateExerciseRequest updateExercise = new UpdateExerciseRequest(
            "Private RDL Updated", "private-rdl-updated", "Revised notes", "FORCA", "AVANCADO");
        assertFalse(exercises.updatePrivateExercise(other, exerciseId, updateExercise));
        assertTrue(exercises.updatePrivateExercise(owner, exerciseId, updateExercise));

        UpdateVariationRequest updateVariation = new UpdateVariationRequest(
            "Dumbbell RDL Updated", "dumbbell-rdl-updated", "Revised variation",
            "Hinge at the hips", "AVANCADO", equipment, List.of(), List.of());
        assertFalse(exercises.updatePrivateVariation(other, exerciseId, variationId, updateVariation));
        assertTrue(exercises.updatePrivateVariation(owner, exerciseId, variationId, updateVariation));

        UUID workoutId = workouts.create(owner, new CreateWorkoutRequest("History workout", null));
        UUID dayId = workouts.createDay(owner, workoutId, new CreateDayRequest("Posterior chain", null));
        workouts.addExercise(owner, dayId, new AddWorkoutExerciseRequest(
            variationId, 90, null,
            List.of(new PrescriptionInput(1, 8, 12, null, 90, null, null, null, null))
        ));

        assertTrue(exercises.findExercise(owner, exerciseId).isPresent());
        assertTrue(exercises.findExercise(other, exerciseId).isEmpty());
        assertFalse(exercises.softDeletePrivateVariation(other, exerciseId, variationId));
        assertTrue(exercises.softDeletePrivateVariation(owner, exerciseId, variationId));
        assertTrue(exercises.findVariation(owner, exerciseId, variationId).isEmpty());

        // Workout records retain their original variation relation and remain readable after soft delete.
        WorkoutDetail workoutAfterVariationDelete = workouts.find(owner, workoutId).orElseThrow();
        assertEquals("Dumbbell RDL Updated",
            workoutAfterVariationDelete.days().getFirst().exercises().getFirst().variationName());

        assertFalse(exercises.softDeletePrivateExercise(other, exerciseId));
        assertTrue(exercises.softDeletePrivateExercise(owner, exerciseId));
        assertTrue(exercises.findExercise(owner, exerciseId).isEmpty());
        assertEquals(1, workouts.find(owner, workoutId).orElseThrow().days()
            .getFirst().exercises().size());

        UpdateExerciseRequest attemptedRestore = new UpdateExerciseRequest(
            "Hijack", "hijack", null, "FORCA", "INICIANTE");
        assertFalse(exercises.updatePrivateExercise(owner, exerciseId, attemptedRestore));
    }

    private UUID createUser(String prefix) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO usuarios (id, nome_completo, email, senha_hash, status)
            VALUES (UUID_TO_BIN(?), 'Private Exercise Test', ?, 'integration-test-hash', 'ATIVO')
            """, id.toString(), prefix + "-" + id + "@vigora.invalid");
        return id;
    }

    private static UUID uuidFromBytes(byte[] bytes) {
        java.nio.ByteBuffer buffer = java.nio.ByteBuffer.wrap(bytes);
        return new UUID(buffer.getLong(), buffer.getLong());
    }
}
