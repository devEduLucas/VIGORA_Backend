package com.fitness.fitness_api.training.controller;

import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import com.fitness.fitness_api.training.service.ExerciseCatalogService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class ExerciseController {

    private final ExerciseCatalogService service;

    public ExerciseController(ExerciseCatalogService service) {
        this.service = service;
    }

    @GetMapping("/exercises")
    @PreAuthorize("hasAuthority('EXERCISE_READ')")
    public Page<ExerciseSummary> search(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "") String category,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.search(userId(jwt), q, category, page, size);
    }

    @GetMapping("/exercises/{id}")
    @PreAuthorize("hasAuthority('EXERCISE_READ')")
    public ExerciseDetail get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.get(userId(jwt), id);
    }

    @PostMapping("/exercises")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('EXERCISE_WRITE_SELF')")
    public ExerciseDetail create(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateExerciseRequest request) {
        return service.create(userId(jwt), request);
    }

    @PutMapping("/exercises/{id}")
    @PreAuthorize("hasAuthority('EXERCISE_WRITE_SELF')")
    public ExerciseDetail update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateExerciseRequest request) {
        return service.update(userId(jwt), id, request);
    }

    @DeleteMapping("/exercises/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('EXERCISE_WRITE_SELF')")
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.delete(userId(jwt), id);
    }

    @PostMapping("/exercises/{id}/variations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('EXERCISE_WRITE_SELF')")
    public VariationSummary createVariation(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody CreateVariationRequest request) {
        return service.createVariation(userId(jwt), id, request);
    }

    @PutMapping("/exercises/{id}/variations/{variationId}")
    @PreAuthorize("hasAuthority('EXERCISE_WRITE_SELF')")
    public VariationSummary updateVariation(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @PathVariable UUID variationId,
            @Valid @RequestBody UpdateVariationRequest request) {
        return service.updateVariation(userId(jwt), id, variationId, request);
    }

    @DeleteMapping("/exercises/{id}/variations/{variationId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('EXERCISE_WRITE_SELF')")
    public void deleteVariation(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @PathVariable UUID variationId) {
        service.deleteVariation(userId(jwt), id, variationId);
    }

    @GetMapping("/muscle-groups")
    @PreAuthorize("hasAuthority('EXERCISE_READ')")
    public List<ReferenceItem> muscleGroups() {
        return service.muscleGroups();
    }

    @GetMapping("/equipment")
    @PreAuthorize("hasAuthority('EXERCISE_READ')")
    public List<ReferenceItem> equipment() {
        return service.equipment();
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
