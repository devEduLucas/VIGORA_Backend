package com.fitness.fitness_api.training.service;

import com.fitness.fitness_api.shared.api.ApiException;
import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import com.fitness.fitness_api.training.repository.ExerciseCatalogRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
public class ExerciseCatalogService {
    private final ExerciseCatalogRepository repository;

    public ExerciseCatalogService(ExerciseCatalogRepository repository) { this.repository = repository; }

    @Transactional(readOnly = true)
    public Page<ExerciseSummary> search(UUID userId, String query, String category, int page, int size) {
        if (page < 0 || size < 1 || size > 100) throw ApiException.badRequest("INVALID_PAGE", "Parâmetros de paginação inválidos.");
        return repository.search(userId, query == null ? "" : query.trim(), category == null ? "" : category, page, size);
    }

    @Transactional(readOnly = true)
    public ExerciseDetail get(UUID userId, UUID exerciseId) {
        return repository.findExercise(userId, exerciseId)
            .orElseThrow(() -> ApiException.notFound("EXERCISE_NOT_FOUND", "Exercício não encontrado."));
    }

    @Transactional(readOnly = true)
    public List<ReferenceItem> muscleGroups() { return repository.muscleGroups(); }

    @Transactional(readOnly = true)
    public List<ReferenceItem> equipment() { return repository.equipment(); }

    @Transactional
    public ExerciseDetail create(UUID userId, CreateExerciseRequest request) {
        try {
            repository.createExercise(userId, UUID.randomUUID(), request);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.conflict("EXERCISE_SLUG_ALREADY_EXISTS", "Já existe um exercício com esse identificador no seu catálogo.");
        }
        return repository.findExerciseBySlugUnavailable();
    }

    @Transactional
    public VariationSummary createVariation(UUID userId, UUID exerciseId, CreateVariationRequest request) {
        if (!repository.exerciseVisible(userId, exerciseId)) {
            throw ApiException.notFound("EXERCISE_NOT_FOUND", "Exercício não encontrado.");
        }
        if (!repository.equipmentActive(request.mainEquipmentId())) {
            throw ApiException.badRequest("INVALID_EQUIPMENT", "O equipamento principal informado não está disponível.");
        }
        if (request.muscles() != null && request.muscles().stream().map(MuscleInput::muscleGroupId).distinct().count() != request.muscles().size()) {
            throw ApiException.badRequest("DUPLICATE_MUSCLE_GROUP", "Um grupo muscular não pode ser repetido na mesma variação.");
        }
        if (request.muscles() != null && request.muscles().stream().anyMatch(m -> !repository.muscleGroupExists(m.muscleGroupId()))) {
            throw ApiException.badRequest("INVALID_MUSCLE_GROUP", "Um dos grupos musculares informados não existe.");
        }
        List<UUID> accessoryIds = request.accessoryEquipmentIds() == null ? List.of() : request.accessoryEquipmentIds();
        if (accessoryIds.stream().distinct().count() != accessoryIds.size()
                || accessoryIds.contains(request.mainEquipmentId())) {
            throw ApiException.badRequest("INVALID_ACCESSORY_EQUIPMENT", "Os equipamentos auxiliares devem ser únicos e diferentes do principal.");
        }
        if (accessoryIds.stream().anyMatch(id -> !repository.equipmentActive(id))) {
            throw ApiException.badRequest("INVALID_ACCESSORY_EQUIPMENT", "Um dos equipamentos auxiliares não está disponível.");
        }
        UUID variationId = UUID.randomUUID();
        try {
            repository.createVariation(userId, exerciseId, variationId, request);
        } catch (DataIntegrityViolationException ex) {
            throw ApiException.conflict("VARIATION_ALREADY_EXISTS", "Já existe uma variação com esse identificador.");
        }
        return repository.findVariation(userId, exerciseId, variationId)
            .orElseThrow(() -> new IllegalStateException("Created variation could not be reloaded."));
    }
}
