package com.fitness.fitness_api.training.repository;

import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class WorkoutEditingIntegrationTest {

    @Autowired private WorkoutRepository workouts;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @Transactional
    void editsDaysExercisesAndPrescriptionsAndReordersWithoutUniqueIndexCollisions() {
        UUID owner = createUser("workout-edit-owner");
        UUID other = createUser("workout-edit-other");
        List<UUID> variations = jdbc.query("""
            SELECT BIN_TO_UUID(id) FROM variacoes_exercicios
            WHERE proprietario_usuario_id IS NULL AND status='ATIVO' AND excluido_em IS NULL
            ORDER BY nome LIMIT 2
            """, (rs, row) -> UUID.fromString(rs.getString(1)));
        assertEquals(2, variations.size());

        UUID workoutId = workouts.create(owner, new CreateWorkoutRequest("Editing workout", "Initial"));
        UUID firstDay = workouts.createDay(owner, workoutId, new CreateDayRequest("Day A", null));
        UUID secondDay = workouts.createDay(owner, workoutId, new CreateDayRequest("Day B", null));

        UUID firstExercise = workouts.addExercise(owner, firstDay, exercise(variations.get(0), 1, 8, 10));
        UUID secondExercise = workouts.addExercise(owner, firstDay, exercise(variations.get(1), 1, 10, 12));
        assertNotNull(firstExercise);
        assertNotNull(secondExercise);

        WorkoutDetail beforeEdit = workouts.find(owner, workoutId).orElseThrow();
        assertEquals(2, beforeEdit.days().size());
        assertEquals(2, beforeEdit.days().getFirst().exercises().size());

        assertNull(workouts.updateDay(other, firstDay, new UpdateDayRequest("Hijack", null)));
        UUID updatedWorkout = workouts.updateDay(owner, firstDay,
            new UpdateDayRequest("Upper body", "Updated training notes"));
        assertEquals(workoutId, updatedWorkout);

        assertFalse(workouts.reorderDays(other, workoutId, List.of(secondDay, firstDay)));
        assertFalse(workouts.reorderDays(owner, workoutId, List.of(firstDay)));
        assertTrue(workouts.reorderDays(owner, workoutId, List.of(secondDay, firstDay)));

        UpdateWorkoutExerciseRequest updateExercise = new UpdateWorkoutExerciseRequest(
            variations.get(1), 120, "Updated prescription",
            List.of(
                new PrescriptionInput(1, 6, 8, new BigDecimal("42.50"), 120, null, null,
                    new BigDecimal("8.0"), "Top set"),
                new PrescriptionInput(2, 8, 10, new BigDecimal("35.00"), 90, null, null,
                    new BigDecimal("7.0"), "Back-off")
            )
        );

        assertNull(workouts.updateWorkoutExercise(other, secondExercise, updateExercise));
        assertEquals(workoutId, workouts.updateWorkoutExercise(owner, secondExercise, updateExercise));

        assertFalse(workouts.reorderExercises(other, firstDay, List.of(secondExercise, firstExercise)));
        assertFalse(workouts.reorderExercises(owner, firstDay, List.of(firstExercise)));
        assertTrue(workouts.reorderExercises(owner, firstDay, List.of(secondExercise, firstExercise)));

        WorkoutDetail updated = workouts.find(owner, workoutId).orElseThrow();
        assertEquals(2, updated.days().size());
        assertEquals(secondDay, updated.days().get(0).id());
        assertEquals(firstDay, updated.days().get(1).id());
        assertEquals(1, updated.days().get(0).order());
        assertEquals(2, updated.days().get(1).order());

        WorkoutDay editedDay = updated.days().get(1);
        assertEquals("Upper body", editedDay.name());
        assertEquals("Updated training notes", editedDay.notes());
        assertEquals(secondExercise, editedDay.exercises().get(0).id());
        assertEquals(firstExercise, editedDay.exercises().get(1).id());
        assertEquals(120, editedDay.exercises().get(0).defaultRestSeconds());
        assertEquals("Updated prescription", editedDay.exercises().get(0).notes());
        assertEquals(2, editedDay.exercises().get(0).prescriptions().size());
        assertEquals(new BigDecimal("42.50"),
            editedDay.exercises().get(0).prescriptions().getFirst().targetLoadKg());
        assertTrue(updated.version() > beforeEdit.version());
    }

    private UUID createUser(String prefix) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO usuarios (id, nome_completo, email, senha_hash, status)
            VALUES (UUID_TO_BIN(?), 'Workout Editing Test', ?, 'integration-test-hash', 'ATIVO')
            """, id.toString(), prefix + "-" + id + "@vigora.invalid");
        return id;
    }

    private AddWorkoutExerciseRequest exercise(UUID variation, int setOrder, int min, int max) {
        return new AddWorkoutExerciseRequest(
            variation, 90, "Initial exercise",
            List.of(new PrescriptionInput(setOrder, min, max, new BigDecimal("25.00"),
                90, null, null, new BigDecimal("7.0"), null))
        );
    }
}
