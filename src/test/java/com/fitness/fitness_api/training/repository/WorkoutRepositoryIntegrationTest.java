package com.fitness.fitness_api.training.repository;

import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class WorkoutRepositoryIntegrationTest {

    @Autowired
    private WorkoutRepository repository;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    @Transactional
    void workoutDaysAreOrderedVersionedAndIsolatedByOwner() {
        UUID ownerId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO usuarios (id, nome_completo, email, senha_hash, status)
            VALUES (UUID_TO_BIN(?), 'Workout Integration Test', ?, 'test-only-hash', 'ATIVO')
            """, ownerId.toString(), "workout-" + ownerId + "@vigora.invalid");

        UUID workoutId = repository.create(ownerId, new CreateWorkoutRequest("Push Pull Legs", "Plan"));
        UUID firstDayId = repository.createDay(ownerId, workoutId,
            new CreateDayRequest("Push", "Chest, shoulders, triceps"));
        UUID secondDayId = repository.createDay(ownerId, workoutId,
            new CreateDayRequest("Pull", "Back and biceps"));

        WorkoutDetail detail = repository.find(ownerId, workoutId).orElseThrow();

        assertEquals(3, detail.version());
        assertEquals(2, detail.days().size());
        assertEquals(firstDayId, detail.days().get(0).id());
        assertEquals(secondDayId, detail.days().get(1).id());
        assertEquals(1, detail.days().get(0).order());
        assertEquals(2, detail.days().get(1).order());
        assertTrue(repository.find(otherUserId, workoutId).isEmpty());
        assertEquals(1, repository.search(ownerId, 0, 20).totalElements());
        assertEquals(0, repository.search(otherUserId, 0, 20).totalElements());
    }

    @Test
    @Transactional
    void softDeletedWorkoutIsNotReturnedByOwnerQueries() {
        UUID ownerId = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO usuarios (id, nome_completo, email, senha_hash, status)
            VALUES (UUID_TO_BIN(?), 'Workout Delete Integration Test', ?, 'test-only-hash', 'ATIVO')
            """, ownerId.toString(), "workout-delete-" + ownerId + "@vigora.invalid");

        UUID workoutId = repository.create(ownerId, new CreateWorkoutRequest("Temporary Plan", null));
        assertTrue(repository.delete(ownerId, workoutId));
        assertTrue(repository.find(ownerId, workoutId).isEmpty());
        assertEquals(0, repository.search(ownerId, 0, 20).totalElements());
    }
}
