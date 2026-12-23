package com.fitness.fitness_api.nutrition.controller;
import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import com.fitness.fitness_api.nutrition.service.NutritionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.time.*;
import java.util.UUID;
@RestController @RequestMapping("/api/v1/nutrition")
public class NutritionController {
 private final NutritionService service;
 public NutritionController(NutritionService service){this.service=service;}
 @GetMapping("/foods") @PreAuthorize("hasAuthority('NUTRITION_READ')")
 public Page<FoodSummary> foods(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="") String q,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size){return service.searchFoods(UUID.fromString(jwt.getSubject()),q,page,size);}
 @GetMapping("/foods/{id}") @PreAuthorize("hasAuthority('NUTRITION_READ')")
 public FoodDetail food(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){return service.getFood(UUID.fromString(jwt.getSubject()),id);}
 @PostMapping("/foods") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAuthority('NUTRITION_WRITE')")
 public FoodDetail createFood(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody CreateFoodRequest r){return service.createFood(UUID.fromString(jwt.getSubject()),r);}
 @GetMapping("/meals") @PreAuthorize("hasAuthority('NUTRITION_READ')")
 public Page<MealSummary> meals(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="0") int page,@RequestParam(defaultValue="20") int size,@RequestParam(required=false) Instant from,@RequestParam(required=false) Instant to){return service.listMeals(UUID.fromString(jwt.getSubject()),page,size,from,to);}
 @PostMapping("/meals") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAuthority('NUTRITION_WRITE')")
 public MealDetail createMeal(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody CreateMealRequest r){return service.createMeal(UUID.fromString(jwt.getSubject()),r);}
 @GetMapping("/meals/{id}") @PreAuthorize("hasAuthority('NUTRITION_READ')")
 public MealDetail meal(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){return service.getMeal(UUID.fromString(jwt.getSubject()),id);}
 @DeleteMapping("/meals/{id}") @ResponseStatus(HttpStatus.NO_CONTENT) @PreAuthorize("hasAuthority('NUTRITION_WRITE')")
 public void deleteMeal(@AuthenticationPrincipal Jwt jwt,@PathVariable UUID id){service.deleteMeal(UUID.fromString(jwt.getSubject()),id);}
 @PostMapping("/goals") @ResponseStatus(HttpStatus.CREATED) @PreAuthorize("hasAuthority('NUTRITION_WRITE')")
 public Goal createGoal(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody GoalRequest r){return service.createGoal(UUID.fromString(jwt.getSubject()),r);}
 @GetMapping("/goals/current") @PreAuthorize("hasAuthority('NUTRITION_READ')")
 public Goal currentGoal(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="") String date){return service.currentGoal(UUID.fromString(jwt.getSubject()),parseDate(date));}
 @GetMapping("/summary/daily") @PreAuthorize("hasAuthority('NUTRITION_READ')")
 public DailySummary daily(@AuthenticationPrincipal Jwt jwt,@RequestParam(defaultValue="") String date){return service.daily(UUID.fromString(jwt.getSubject()),parseDate(date));}
 private LocalDate parseDate(String value){if(value==null||value.isBlank())return null;try{return LocalDate.parse(value);}catch(java.time.format.DateTimeParseException ex){throw com.fitness.fitness_api.shared.api.ApiException.badRequest("INVALID_DATE","A data deve utilizar o formato yyyy-MM-dd.");}}
}
