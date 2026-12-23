package com.fitness.fitness_api.identity.controller;
import com.fitness.fitness_api.identity.dto.ProfileDtos.*;
import com.fitness.fitness_api.identity.service.ProfileService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.*;
@RestController @RequestMapping("/api/v1/users/me")
public class ProfileController {
 private final ProfileService service;
 public ProfileController(ProfileService service){this.service=service;}
 @GetMapping("/profile") @PreAuthorize("hasAuthority('PROFILE_READ_SELF')")
 public ProfileResponse profile(@AuthenticationPrincipal Jwt jwt){return service.get(id(jwt));}
 @PutMapping("/profile") @PreAuthorize("hasAuthority('PROFILE_UPDATE_SELF')")
 public ProfileResponse update(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody ProfileUpdateRequest r){return service.update(id(jwt),r);}
 @GetMapping("/measures") @PreAuthorize("hasAuthority('PROFILE_READ_SELF')")
 public ProfileService.Page<Measure> measures(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.measures(id(jwt),page,size);}
 @PostMapping("/measures") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAuthority('PROFILE_UPDATE_SELF')")
 public Measure addMeasure(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody MeasureRequest r){return service.addMeasure(id(jwt),r);}
 @GetMapping("/objectives") @PreAuthorize("hasAuthority('PROFILE_READ_SELF')")
 public List<Objective> objectives(@AuthenticationPrincipal Jwt jwt){return service.objectives(id(jwt));}
 @PostMapping("/objectives") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAuthority('PROFILE_UPDATE_SELF')")
 public Objective addObjective(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody ObjectiveRequest r){return service.addObjective(id(jwt),r);}
 @PatchMapping("/objectives/{id}/status") @PreAuthorize("hasAuthority('PROFILE_UPDATE_SELF')")
 public void objectiveStatus(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id,@Valid @RequestBody ObjectiveStatusRequest r){service.objectiveStatus(id(jwt),id,r);}
 @GetMapping("/restrictions") @PreAuthorize("hasAuthority('PROFILE_READ_SELF')")
 public List<Restriction> restrictions(@AuthenticationPrincipal Jwt jwt){return service.restrictions(id(jwt));}
 @PostMapping("/restrictions") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAuthority('PROFILE_UPDATE_SELF')")
 public Restriction addRestriction(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody RestrictionRequest r){return service.addRestriction(id(jwt),r);}
 @DeleteMapping("/restrictions/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) @PreAuthorize("hasAuthority('PROFILE_UPDATE_SELF')")
 public void deleteRestriction(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){service.deleteRestriction(id(jwt),id);}
 @GetMapping("/consents") @PreAuthorize("hasAuthority('PROFILE_READ_SELF')")
 public List<Consent> consents(@AuthenticationPrincipal Jwt jwt){return service.consents(id(jwt));}
 @PostMapping("/consents") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAuthority('PROFILE_UPDATE_SELF')")
 public Consent addConsent(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody ConsentRequest r){return service.addConsent(id(jwt),r);}
 @DeleteMapping("/consents/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) @PreAuthorize("hasAuthority('PROFILE_UPDATE_SELF')")
 public void revokeConsent(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){service.revokeConsent(id(jwt),id);}
 private UUID id(Jwt jwt){return UUID.fromString(jwt.getSubject());}
}
