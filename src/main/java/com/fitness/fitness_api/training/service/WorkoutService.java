package com.fitness.fitness_api.training.service;

import com.fitness.fitness_api.shared.api.ApiException;
import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import com.fitness.fitness_api.training.repository.WorkoutRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class WorkoutService {

    private final WorkoutRepository repository;

    public WorkoutService(WorkoutRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Page<WorkoutSummary> search(UUID userId, int page, int size) {
        validatePage(page, size);
        return repository.search(userId, page, size);
    }

    @Transactional(readOnly = true)
    public WorkoutDetail get(UUID userId, UUID id) {
        return repository.find(userId, id)
            .orElseThrow(() -> workoutNotFound());
    }

    @Transactional
    public WorkoutDetail create(UUID userId, CreateWorkoutRequest request) {
        return get(userId, repository.create(userId, request));
    }

    @Transactional
    public WorkoutDetail update(UUID userId, UUID id, UpdateWorkoutRequest request) {
        if (!repository.update(userId, id, request)) {
            throw workoutNotFound();
        }
        return get(userId, id);
    }

    @Transactional
    public void delete(UUID userId, UUID id) {
        if (!repository.delete(userId, id)) {
            throw workoutNotFound();
        }
    }

    @Transactional
    public WorkoutDetail createDay(UUID userId, UUID workoutId, CreateDayRequest request) {
        try {
            UUID dayId = repository.createDay(userId, workoutId, request);
            if (dayId == null) {
                throw workoutNotFound();
            }
            return get(userId, workoutId);
        } catch (IllegalStateException exception) {
            throw ApiException.conflict("WORKOUT_DAY_LIMIT_REACHED",
                "A ficha já atingiu o limite de dias de treino.");
        }
    }

    @Transactional
    public WorkoutDetail updateDay(UUID userId, UUID dayId, UpdateDayRequest request) {
        UUID workoutId = repository.updateDay(userId, dayId, request);
        if (workoutId == null) {
            throw ApiException.notFound("WORKOUT_DAY_NOT_FOUND", "Dia de treino não encontrado.");
        }
        return get(userId, workoutId);
    }

    @Transactional
    public WorkoutDetail reorderDays(UUID userId, UUID workoutId, ReorderItemsRequest request) {
        if (!repository.ownsWorkout(userId, workoutId)) {
            throw workoutNotFound();
        }
        validateOrder(request.orderedIds(), "INVALID_DAY_ORDER",
            "A ordenação deve conter todos os dias da ficha uma única vez.");
        if (!repository.reorderDays(userId, workoutId, request.orderedIds())) {
            throw ApiException.badRequest("INVALID_DAY_ORDER",
                "A ordenação deve conter todos os dias da ficha uma única vez.");
        }
        return get(userId, workoutId);
    }

    @Transactional
    public WorkoutDetail addExercise(UUID userId, UUID dayId, AddWorkoutExerciseRequest request) {
        validatePrescriptions(request.prescriptions());
        UUID workoutId = repository.workoutIdForDay(dayId, userId);
        if (workoutId == null) {
            throw ApiException.notFound("WORKOUT_DAY_NOT_FOUND", "Dia de treino não encontrado.");
        }
        try {
            if (repository.addExercise(userId, dayId, request) == null) {
                throw ApiException.badRequest("INVALID_VARIATION",
                    "A variação não existe, não está ativa ou não pertence ao usuário.");
            }
        } catch (IllegalStateException exception) {
            throw ApiException.conflict("WORKOUT_EXERCISE_LIMIT_REACHED",
                "O dia já atingiu o limite de exercícios planejados.");
        } catch (DataIntegrityViolationException exception) {
            throw ApiException.conflict("INVALID_WORKOUT_EXERCISE",
                "A combinação de exercício ou prescrição viola uma regra da ficha.");
        }
        return get(userId, workoutId);
    }

    @Transactional
    public WorkoutDetail updateWorkoutExercise(
            UUID userId, UUID exerciseId, UpdateWorkoutExerciseRequest request) {
        validatePrescriptions(request.prescriptions());
        UUID workoutId = repository.workoutIdForExercise(exerciseId, userId);
        if (workoutId == null) {
            throw ApiException.notFound("WORKOUT_EXERCISE_NOT_FOUND",
                "Exercício planejado não encontrado.");
        }
        try {
            UUID updatedWorkoutId = repository.updateWorkoutExercise(userId, exerciseId, request);
            if (updatedWorkoutId == null) {
                throw ApiException.badRequest("INVALID_VARIATION",
                    "A variação não existe, não está ativa ou não pertence ao usuário.");
            }
            return get(userId, updatedWorkoutId);
        } catch (DataIntegrityViolationException exception) {
            throw ApiException.conflict("INVALID_WORKOUT_EXERCISE",
                "A combinação de exercício ou prescrição viola uma regra da ficha.");
        }
    }

    @Transactional
    public WorkoutDetail reorderExercises(UUID userId, UUID dayId, ReorderItemsRequest request) {
        UUID workoutId = repository.workoutIdForDay(dayId, userId);
        if (workoutId == null) {
            throw ApiException.notFound("WORKOUT_DAY_NOT_FOUND", "Dia de treino não encontrado.");
        }
        validateOrder(request.orderedIds(), "INVALID_EXERCISE_ORDER",
            "A ordenação deve conter todos os exercícios do dia uma única vez.");
        if (!repository.reorderExercises(userId, dayId, request.orderedIds())) {
            throw ApiException.badRequest("INVALID_EXERCISE_ORDER",
                "A ordenação deve conter todos os exercícios do dia uma única vez.");
        }
        return get(userId, workoutId);
    }

    @Transactional
    public WorkoutDetail deleteDay(UUID userId, UUID dayId) {
        UUID workoutId = repository.workoutIdForDay(dayId, userId);
        if (workoutId == null) {
            throw ApiException.notFound("WORKOUT_DAY_NOT_FOUND", "Dia de treino não encontrado.");
        }
        repository.deleteDay(userId, dayId);
        return get(userId, workoutId);
    }

    @Transactional
    public WorkoutDetail deleteExercise(UUID userId, UUID exerciseId) {
        UUID workoutId = repository.workoutIdForExercise(exerciseId, userId);
        if (workoutId == null) {
            throw ApiException.notFound("WORKOUT_EXERCISE_NOT_FOUND",
                "Exercício da ficha não encontrado.");
        }
        repository.deleteExercise(userId, exerciseId);
        return get(userId, workoutId);
    }

    private void validatePrescriptions(List<PrescriptionInput> prescriptions) {
        if (prescriptions.stream().map(PrescriptionInput::order).distinct().count() != prescriptions.size()) {
            throw ApiException.badRequest("DUPLICATE_PRESCRIPTION_ORDER",
                "A ordem das prescrições deve ser única.");
        }
        if (prescriptions.stream().anyMatch(p ->
                p.repsMin() != null && p.repsMax() != null && p.repsMax() < p.repsMin())) {
            throw ApiException.badRequest("INVALID_REPETITION_RANGE",
                "O máximo de repetições não pode ser menor que o mínimo.");
        }
    }

    private void validateOrder(List<UUID> orderedIds, String code, String message) {
        if (orderedIds == null || orderedIds.isEmpty()
                || orderedIds.size() > 100
                || orderedIds.stream().anyMatch(Objects::isNull)
                || new HashSet<>(orderedIds).size() != orderedIds.size()) {
            throw ApiException.badRequest(code, message);
        }
    }

    private void validatePage(int page, int size) {
        if (page < 0 || page > 1_000_000 || size < 1 || size > 100) {
            throw ApiException.badRequest("INVALID_PAGE", "Parâmetros de paginação inválidos.");
        }
    }

    private static ApiException workoutNotFound() {
        return ApiException.notFound("WORKOUT_NOT_FOUND", "Ficha de treino não encontrada.");
    }
}
