package com.fitness.fitness_api.training.controller;
import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import com.fitness.fitness_api.training.service.TrainingSessionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;
@RestController @RequestMapping("/api/v1/training-sessions")
@PreAuthorize("hasAuthority('WORKOUT_READ')")
public class TrainingSessionController {
 private final TrainingSessionService service;
 public TrainingSessionController(TrainingSessionService service){this.service=service;}
 @GetMapping public Page<SessionSummary> history(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.history(UUID.fromString(jwt.getSubject()),page,size);}
 @GetMapping("/{id}") public SessionDetail get(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){return service.get(UUID.fromString(jwt.getSubject()),id);}
 @PostMapping("/sync") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
 public SessionDetail sync(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody SessionSyncRequest request){return service.sync(UUID.fromString(jwt.getSubject()),request);}
 @PostMapping("/{id}/complete") @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
 public SessionDetail complete(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@Valid @RequestBody CompleteSessionRequest r){return service.complete(UUID.fromString(jwt.getSubject()),id,r);}
 @PostMapping("/{id}/cancel") @PreAuthorize("hasAuthority('WORKOUT_WRITE')")
 public SessionDetail cancel(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){return service.cancel(UUID.fromString(jwt.getSubject()),id);}
}
