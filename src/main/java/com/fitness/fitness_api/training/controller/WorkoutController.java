package com.fitness.fitness_api.training.controller;

import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import com.fitness.fitness_api.training.service.WorkoutService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
public class WorkoutController {

    private final WorkoutService service;

    public WorkoutController(WorkoutService service) {
        this.service = service;
    }

    @GetMapping("/workouts")
    @PreAuthorize("hasAuthority('WORKOUT_READ')")
    public Page<WorkoutSummary> search(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.search(userId(jwt), page, size);
    }

    @PostMapping("/workouts")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
    public WorkoutDetail create(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateWorkoutRequest request) {
        return service.create(userId(jwt), request);
    }

    @GetMapping("/workouts/{id}")
    @PreAuthorize("hasAuthority('WORKOUT_READ')")
    public WorkoutDetail get(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.get(userId(jwt), id);
    }

    @PatchMapping("/workouts/{id}")
    @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
    public WorkoutDetail update(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateWorkoutRequest request) {
        return service.update(userId(jwt), id, request);
    }

    @DeleteMapping("/workouts/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
    public void delete(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.delete(userId(jwt), id);
    }

    @PostMapping("/workouts/{id}/days")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
    public WorkoutDetail createDay(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody CreateDayRequest request) {
        return service.createDay(userId(jwt), id, request);
    }

    @PutMapping("/workouts/{id}/days/order")
    @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
    public WorkoutDetail reorderDays(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody ReorderItemsRequest request) {
        return service.reorderDays(userId(jwt), id, request);
    }

    @PutMapping("/workout-days/{id}")
    @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
    public WorkoutDetail updateDay(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateDayRequest request) {
        return service.updateDay(userId(jwt), id, request);
    }

    @PostMapping("/workout-days/{id}/exercises")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
    public WorkoutDetail addExercise(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody AddWorkoutExerciseRequest request) {
        return service.addExercise(userId(jwt), id, request);
    }

    @PutMapping("/workout-days/{id}/exercises/order")
    @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
    public WorkoutDetail reorderExercises(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody ReorderItemsRequest request) {
        return service.reorderExercises(userId(jwt), id, request);
    }

    @DeleteMapping("/workout-days/{id}")
    @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
    public WorkoutDetail deleteDay(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.deleteDay(userId(jwt), id);
    }

    @PutMapping("/workout-exercises/{id}")
    @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
    public WorkoutDetail updateExercise(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateWorkoutExerciseRequest request) {
        return service.updateWorkoutExercise(userId(jwt), id, request);
    }

    @DeleteMapping("/workout-exercises/{id}")
    @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
    public WorkoutDetail deleteExercise(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.deleteExercise(userId(jwt), id);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
