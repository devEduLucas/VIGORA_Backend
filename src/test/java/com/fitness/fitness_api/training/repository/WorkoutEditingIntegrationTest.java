package com.fitness.fitness_api.training.repository;

import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class WorkoutEditingIntegrationTest {

    @Autowired private WorkoutRepository workouts;
    @Autowired private TrainingSessionRepository sessions;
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

    @Test
    @Transactional
    void repeatedIdenticalPutRequestsPreserveWorkoutVersionAndPrescriptionIdentity() {
        UUID owner = createUser("workout-idempotency-owner");
        UUID variationId = UUID.fromString(jdbc.queryForObject("""
            SELECT BIN_TO_UUID(id) FROM variacoes_exercicios
            WHERE proprietario_usuario_id IS NULL AND status='ATIVO' AND excluido_em IS NULL
            ORDER BY nome LIMIT 1
            """, String.class));

        UUID workoutId = workouts.create(owner,
            new CreateWorkoutRequest("Stable workout", "Stable description"));
        UUID dayId = workouts.createDay(owner, workoutId,
            new CreateDayRequest("Stable day", "Stable day notes"));
        UUID exerciseId = workouts.addExercise(owner, dayId,
            new AddWorkoutExerciseRequest(
                variationId, 90, "Initial exercise",
                List.of(new PrescriptionInput(1, 8, 10, new BigDecimal("25.00"), 90,
                    null, null, new BigDecimal("7.0"), null))
            ));

        int originalVersion = workouts.find(owner, workoutId).orElseThrow().version();
        List<UUID> originalPrescriptionIds = prescriptionIds(exerciseId);

        assertTrue(workouts.update(owner, workoutId,
            new UpdateWorkoutRequest("Stable workout", "Stable description", true)));
        assertEquals(workoutId, workouts.updateDay(owner, dayId,
            new UpdateDayRequest("Stable day", "Stable day notes")));
        assertTrue(workouts.reorderDays(owner, workoutId, List.of(dayId)));

        // Numerically equal decimal values with different scales must also be treated as unchanged.
        UpdateWorkoutExerciseRequest unchangedExercise = new UpdateWorkoutExerciseRequest(
            variationId, 90, "Initial exercise",
            List.of(new PrescriptionInput(1, 8, 10, new BigDecimal("25.0000"), 90,
                null, null, new BigDecimal("7.000"), null))
        );
        assertEquals(workoutId, workouts.updateWorkoutExercise(owner, exerciseId, unchangedExercise));
        assertTrue(workouts.reorderExercises(owner, dayId, List.of(exerciseId)));

        WorkoutDetail after = workouts.find(owner, workoutId).orElseThrow();
        assertEquals(originalVersion, after.version());
        assertEquals(originalPrescriptionIds, prescriptionIds(exerciseId));
        assertEquals(1, after.days().size());
        assertEquals(1, after.days().getFirst().exercises().size());
    }

    @Test
    @Transactional
    void editingAWorkoutDoesNotRewriteSnapshotsOfAnExistingSession() {
        UUID owner = createUser("workout-snapshot-owner");
        List<UUID> variations = jdbc.query("""
            SELECT BIN_TO_UUID(id) FROM variacoes_exercicios
            WHERE proprietario_usuario_id IS NULL AND status='ATIVO' AND excluido_em IS NULL
            ORDER BY nome LIMIT 2
            """, (rs, row) -> UUID.fromString(rs.getString(1)));
        assertEquals(2, variations.size());

        UUID workoutId = workouts.create(owner, new CreateWorkoutRequest("Original workout", "Original description"));
        UUID dayId = workouts.createDay(owner, workoutId, new CreateDayRequest("Original day", "Original notes"));
        UUID plannedExerciseId = workouts.addExercise(owner, dayId, exercise(variations.get(0), 1, 8, 10));

        UUID sessionId = UUID.randomUUID();
        UUID sessionExerciseId = UUID.randomUUID();
        UUID setId = UUID.randomUUID();
        sessions.lockUser(owner);
        SessionSyncRequest sessionRequest = new SessionSyncRequest(
            sessionId, workoutId, dayId, "America/Sao_Paulo",
            Instant.parse("2026-12-23T10:00:00Z"), "Historical session",
            List.of(new SessionExerciseInput(
                sessionExerciseId, plannedExerciseId, variations.get(0), 1,
                null, null, "Session exercise snapshot",
                List.of(new SessionSetInput(
                    setId, 1, "NORMAL", 9, new BigDecimal("27.50"), 90,
                    null, null, new BigDecimal("7.0"), null, null, "Completed set"
                ))
            ))
        );
        sessions.create(owner, sessionRequest, "snapshot-integrity-test");
        assertTrue(sessions.complete(owner, sessionId,
            Instant.parse("2026-12-23T10:45:00Z"), new BigDecimal("8.0"),
            "Completed before editing", new BigDecimal("55.00")));

        SessionDetail before = sessions.find(owner, sessionId);
        assertNotNull(before);
        assertEquals("CONCLUIDA", before.status());
        assertEquals(Instant.parse("2026-12-23T10:45:00Z"), before.finishedAt());
        assertEquals(new BigDecimal("55.00"), before.estimatedCalories());
        assertEquals("Original workout", before.workoutName());
        assertEquals("Original day", before.dayName());
        assertEquals("Session exercise snapshot", before.exercises().getFirst().notes());
        assertEquals(new BigDecimal("25.00"),
            before.exercises().getFirst().prescriptions().getFirst().targetLoadKg());

        assertTrue(workouts.update(owner, workoutId,
            new UpdateWorkoutRequest("Renamed workout", "Changed description", true)));
        assertEquals(workoutId, workouts.updateDay(owner, dayId,
            new UpdateDayRequest("Renamed day", "Changed notes")));
        assertEquals(workoutId, workouts.updateWorkoutExercise(owner, plannedExerciseId,
            new UpdateWorkoutExerciseRequest(
                variations.get(1), 120, "Current plan only",
                List.of(new PrescriptionInput(1, 6, 8, new BigDecimal("42.50"), 120,
                    null, null, new BigDecimal("8.0"), "New plan prescription"))
            )
        ));

        SessionDetail after = sessions.find(owner, sessionId);
        assertEquals("CONCLUIDA", after.status());
        assertEquals(Instant.parse("2026-12-23T10:45:00Z"), after.finishedAt());
        assertEquals(new BigDecimal("55.00"), after.estimatedCalories());
        assertEquals("Original workout", after.workoutName());
        assertEquals("Original day", after.dayName());
        assertEquals(variations.get(0), after.exercises().getFirst().variationId());
        assertEquals(before.exercises().getFirst().exerciseNameSnapshot(),
            after.exercises().getFirst().exerciseNameSnapshot());
        assertEquals(before.exercises().getFirst().variationNameSnapshot(),
            after.exercises().getFirst().variationNameSnapshot());
        assertEquals("Session exercise snapshot", after.exercises().getFirst().notes());
        assertEquals(new BigDecimal("25.00"),
            after.exercises().getFirst().prescriptions().getFirst().targetLoadKg());
        assertEquals(new BigDecimal("27.50"),
            after.exercises().getFirst().sets().getFirst().loadKg());

        Integer plannedReferenceCount = jdbc.queryForObject("""
            SELECT COUNT(*) FROM exercicios_sessao
            WHERE id=UUID_TO_BIN(?) AND exercicio_treino_id=UUID_TO_BIN(?)
            """, Integer.class, sessionExerciseId.toString(), plannedExerciseId.toString());
        assertEquals(1, plannedReferenceCount);
    }

    private List<UUID> prescriptionIds(UUID exerciseId) {
        return jdbc.query("""
            SELECT BIN_TO_UUID(id) FROM prescricoes_series
            WHERE exercicio_treino_id=UUID_TO_BIN(?) ORDER BY ordem
            """, (rs, row) -> UUID.fromString(rs.getString(1)), exerciseId.toString());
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
