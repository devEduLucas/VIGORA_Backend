package com.fitness.fitness_api.nutrition.controller;

import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import com.fitness.fitness_api.nutrition.service.NutritionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/nutrition")
public class NutritionController {

    private final NutritionService service;

    public NutritionController(NutritionService service) {
        this.service = service;
    }

    @GetMapping("/foods")
    @PreAuthorize("hasAuthority('NUTRITION_READ')")
    public Page<FoodSummary> foods(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "") String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.searchFoods(userId(jwt), q, page, size);
    }

    @GetMapping("/foods/{id}")
    @PreAuthorize("hasAuthority('NUTRITION_READ')")
    public FoodDetail food(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.getFood(userId(jwt), id);
    }

    @PostMapping("/foods")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('NUTRITION_WRITE')")
    public FoodDetail createFood(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateFoodRequest request) {
        return service.createFood(userId(jwt), request);
    }

    @PutMapping("/foods/{id}")
    @PreAuthorize("hasAuthority('NUTRITION_WRITE')")
    public FoodDetail updateFood(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody CreateFoodRequest request) {
        return service.updateFood(userId(jwt), id, request);
    }

    @DeleteMapping("/foods/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('NUTRITION_WRITE')")
    public void deleteFood(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.deleteFood(userId(jwt), id);
    }

    @GetMapping("/meals")
    @PreAuthorize("hasAuthority('NUTRITION_READ')")
    public Page<MealSummary> meals(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to) {
        return service.listMeals(userId(jwt), page, size, from, to);
    }

    @PostMapping("/meals")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('NUTRITION_WRITE')")
    public MealDetail createMeal(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody CreateMealRequest request) {
        return service.createMeal(userId(jwt), request);
    }

    @PutMapping("/meals/{id}")
    @PreAuthorize("hasAuthority('NUTRITION_WRITE')")
    public MealDetail updateMeal(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody CreateMealRequest request) {
        return service.updateMeal(userId(jwt), id, request);
    }

    @GetMapping("/meals/{id}")
    @PreAuthorize("hasAuthority('NUTRITION_READ')")
    public MealDetail meal(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        return service.getMeal(userId(jwt), id);
    }

    @DeleteMapping("/meals/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasAuthority('NUTRITION_WRITE')")
    public void deleteMeal(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
        service.deleteMeal(userId(jwt), id);
    }

    @PostMapping("/goals")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('NUTRITION_WRITE')")
    public Goal createGoal(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody GoalRequest request) {
        return service.createGoal(userId(jwt), request);
    }

    @PutMapping("/goals/{id}")
    @PreAuthorize("hasAuthority('NUTRITION_WRITE')")
    public Goal updateGoal(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody GoalRequest request) {
        return service.updateGoal(userId(jwt), id, request);
    }

    @PatchMapping("/goals/{id}/end")
    @PreAuthorize("hasAuthority('NUTRITION_WRITE')")
    public Goal endGoal(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable UUID id,
            @Valid @RequestBody GoalEndRequest request) {
        return service.endGoal(userId(jwt), id, request);
    }

    @GetMapping("/goals/current")
    @PreAuthorize("hasAuthority('NUTRITION_READ')")
    public Goal currentGoal(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "") String date) {
        return service.currentGoal(userId(jwt), parseDate(date));
    }

    @GetMapping("/summary/daily")
    @PreAuthorize("hasAuthority('NUTRITION_READ')")
    public DailySummary daily(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(defaultValue = "") String date) {
        return service.daily(userId(jwt), parseDate(date));
    }

    private LocalDate parseDate(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException exception) {
            throw com.fitness.fitness_api.shared.api.ApiException.badRequest(
                "INVALID_DATE", "A data deve utilizar o formato yyyy-MM-dd.");
        }
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
