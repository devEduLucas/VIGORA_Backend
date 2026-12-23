package com.fitness.fitness_api.training.service;

import com.fitness.fitness_api.shared.api.ApiException;
import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import com.fitness.fitness_api.training.repository.ExerciseCatalogRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class ExerciseCatalogService {

    private final ExerciseCatalogRepository repository;

    public ExerciseCatalogService(ExerciseCatalogRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public Page<ExerciseSummary> search(UUID userId, String query, String category, int page, int size) {
        validatePage(page, size);
        return repository.search(userId, query == null ? "" : query.trim(),
            category == null ? "" : category.trim(), page, size);
    }

    @Transactional(readOnly = true)
    public ExerciseDetail get(UUID userId, UUID exerciseId) {
        return repository.findExercise(userId, exerciseId)
            .orElseThrow(() -> ApiException.notFound("EXERCISE_NOT_FOUND", "Exercício não encontrado."));
    }

    @Transactional(readOnly = true)
    public List<ReferenceItem> muscleGroups() {
        return repository.muscleGroups();
    }

    @Transactional(readOnly = true)
    public List<ReferenceItem> equipment() {
        return repository.equipment();
    }

    @Transactional
    public ExerciseDetail create(UUID userId, CreateExerciseRequest request) {
        UUID id = UUID.randomUUID();
        try {
            repository.createExercise(userId, id, request);
        } catch (DataIntegrityViolationException exception) {
            throw ApiException.conflict("EXERCISE_SLUG_ALREADY_EXISTS",
                "Já existe um exercício com esse identificador no seu catálogo.");
        }
        return get(userId, id);
    }

    @Transactional
    public ExerciseDetail update(UUID userId, UUID exerciseId, UpdateExerciseRequest request) {
        try {
            if (!repository.updatePrivateExercise(userId, exerciseId, request)) {
                throw exerciseNotFound();
            }
        } catch (DataIntegrityViolationException exception) {
            throw ApiException.conflict("EXERCISE_SLUG_ALREADY_EXISTS",
                "Já existe um exercício com esse identificador no seu catálogo.");
        }
        return get(userId, exerciseId);
    }

    @Transactional
    public void delete(UUID userId, UUID exerciseId) {
        if (!repository.softDeletePrivateExercise(userId, exerciseId)) {
            throw exerciseNotFound();
        }
    }

    @Transactional
    public VariationSummary createVariation(UUID userId, UUID exerciseId, CreateVariationRequest request) {
        if (!repository.exerciseVisible(userId, exerciseId)) {
            throw exerciseNotFound();
        }
        validateVariation(request.mainEquipmentId(), request.muscles(), request.accessoryEquipmentIds());

        UUID variationId = UUID.randomUUID();
        try {
            repository.createVariation(userId, exerciseId, variationId, request);
        } catch (DataIntegrityViolationException exception) {
            throw ApiException.conflict("VARIATION_ALREADY_EXISTS",
                "Já existe uma variação com esse identificador.");
        }
        return repository.findVariation(userId, exerciseId, variationId)
            .orElseThrow(() -> new IllegalStateException("Created variation could not be reloaded."));
    }

    @Transactional
    public VariationSummary updateVariation(
            UUID userId, UUID exerciseId, UUID variationId, UpdateVariationRequest request) {
        validateVariation(request.mainEquipmentId(), request.muscles(), request.accessoryEquipmentIds());

        try {
            if (!repository.updatePrivateVariation(userId, exerciseId, variationId, request)) {
                throw variationNotFound();
            }
        } catch (DataIntegrityViolationException exception) {
            throw ApiException.conflict("VARIATION_ALREADY_EXISTS",
                "Já existe uma variação com esse identificador.");
        }

        return repository.findVariation(userId, exerciseId, variationId)
            .orElseThrow(ExerciseCatalogService::variationNotFound);
    }

    @Transactional
    public void deleteVariation(UUID userId, UUID exerciseId, UUID variationId) {
        if (!repository.softDeletePrivateVariation(userId, exerciseId, variationId)) {
            throw variationNotFound();
        }
    }

    private void validateVariation(UUID mainEquipmentId, List<MuscleInput> muscles, List<UUID> accessories) {
        if (!repository.equipmentActive(mainEquipmentId)) {
            throw ApiException.badRequest("INVALID_EQUIPMENT",
                "O equipamento principal informado não está disponível.");
        }

        if (muscles != null
                && muscles.stream().map(MuscleInput::muscleGroupId).distinct().count() != muscles.size()) {
            throw ApiException.badRequest("DUPLICATE_MUSCLE_GROUP",
                "Um grupo muscular não pode ser repetido na mesma variação.");
        }

        if (muscles != null && muscles.stream().anyMatch(m -> !repository.muscleGroupExists(m.muscleGroupId()))) {
            throw ApiException.badRequest("INVALID_MUSCLE_GROUP",
                "Um dos grupos musculares informados não existe.");
        }

        List<UUID> accessoryIds = accessories == null ? List.of() : accessories;
        if (accessoryIds.stream().distinct().count() != accessoryIds.size()
                || accessoryIds.contains(mainEquipmentId)) {
            throw ApiException.badRequest("INVALID_ACCESSORY_EQUIPMENT",
                "Os equipamentos auxiliares devem ser únicos e diferentes do principal.");
        }

        if (accessoryIds.stream().anyMatch(id -> !repository.equipmentActive(id))) {
            throw ApiException.badRequest("INVALID_ACCESSORY_EQUIPMENT",
                "Um dos equipamentos auxiliares não está disponível.");
        }
    }

    private void validatePage(int page, int size) {
        if (page < 0 || size < 1 || size > 100) {
            throw ApiException.badRequest("INVALID_PAGE", "Parâmetros de paginação inválidos.");
        }
    }

    private static ApiException exerciseNotFound() {
        return ApiException.notFound("EXERCISE_NOT_FOUND", "Exercício particular não encontrado.");
    }

    private static ApiException variationNotFound() {
        return ApiException.notFound("VARIATION_NOT_FOUND", "Variação particular não encontrada.");
    }
}
