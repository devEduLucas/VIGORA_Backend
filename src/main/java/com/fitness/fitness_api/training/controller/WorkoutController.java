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
@RestController @RequestMapping("/api/v1")
public class WorkoutController {
 private final WorkoutService service;
 public WorkoutController(WorkoutService service){this.service=service;}
 @GetMapping("/workouts") @PreAuthorize("hasAuthority('WORKOUT_READ')")
 public Page<WorkoutSummary> search(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.search(UUID.fromString(jwt.getSubject()),page,size);}
 @PostMapping("/workouts") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
 public WorkoutDetail create(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody CreateWorkoutRequest r){return service.create(UUID.fromString(jwt.getSubject()),r);}
 @GetMapping("/workouts/{id}") @PreAuthorize("hasAuthority('WORKOUT_READ')")
 public WorkoutDetail get(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){return service.get(UUID.fromString(jwt.getSubject()),id);}
 @PatchMapping("/workouts/{id}") @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
 public WorkoutDetail update(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@Valid @RequestBody UpdateWorkoutRequest r){return service.update(UUID.fromString(jwt.getSubject()),id,r);}
 @DeleteMapping("/workouts/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
 public void delete(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){service.delete(UUID.fromString(jwt.getSubject()),id);}
 @PostMapping("/workouts/{id}/days") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
 public WorkoutDetail createDay(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@Valid @RequestBody CreateDayRequest r){return service.createDay(UUID.fromString(jwt.getSubject()),id,r);}
 @PostMapping("/workout-days/{id}/exercises") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
 public WorkoutDetail addExercise(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@Valid @RequestBody AddWorkoutExerciseRequest r){return service.addExercise(UUID.fromString(jwt.getSubject()),id,r);}
 @DeleteMapping("/workout-days/{id}") @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
 public WorkoutDetail deleteDay(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){return service.deleteDay(UUID.fromString(jwt.getSubject()),id);}
 @DeleteMapping("/workout-exercises/{id}") @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
 public WorkoutDetail deleteExercise(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){return service.deleteExercise(UUID.fromString(jwt.getSubject()),id);}
}
