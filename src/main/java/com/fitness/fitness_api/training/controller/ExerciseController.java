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
    public ExerciseController(ExerciseCatalogService service) { this.service = service; }

    @GetMapping("/exercises")
    @PreAuthorize("hasAuthority('TRAINING_READ_SELF')")
    public Page<ExerciseSummary> search(@AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "") String category,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "20") int size) {
        return service.search(UUID.fromString(jwt.getSubject()), q, category, page, size);
    }

    @GetMapping("/exercises/{id}")
    @PreAuthorize("hasAuthority('TRAINING_READ_SELF')")
    public ExerciseDetail get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.get(UUID.fromString(jwt.getSubject()), id);
    }

    @PostMapping("/exercises")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('TRAINING_WRITE_SELF')")
    public ExerciseDetail create(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody CreateExerciseRequest request) {
        return service.create(UUID.fromString(jwt.getSubject()), request);
    }

    @PostMapping("/exercises/{id}/variations")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('TRAINING_WRITE_SELF')")
    public VariationSummary createVariation(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id,
                                             @Valid @RequestBody CreateVariationRequest request) {
        return service.createVariation(UUID.fromString(jwt.getSubject()), id, request);
    }

    @GetMapping("/muscle-groups")
    @PreAuthorize("hasAuthority('TRAINING_READ_SELF')")
    public List<ReferenceItem> muscleGroups() { return service.muscleGroups(); }

    @GetMapping("/equipment")
    @PreAuthorize("hasAuthority('TRAINING_READ_SELF')")
    public List<ReferenceItem> equipment() { return service.equipment(); }
}
