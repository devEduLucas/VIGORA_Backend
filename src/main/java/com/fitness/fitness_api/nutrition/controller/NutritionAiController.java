package com.fitness.fitness_api.nutrition.controller;

import com.fitness.fitness_api.nutrition.dto.NutritionAiDtos.*;
import com.fitness.fitness_api.nutrition.service.NutritionAiService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/nutrition/ai")
public class NutritionAiController {

    private final NutritionAiService service;

    public NutritionAiController(NutritionAiService service) {
        this.service = service;
    }

    @PostMapping("/analyze")
    @PreAuthorize("hasAuthority('NUTRITION_WRITE')")
    public AiMealAnalysisResponse analyze(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody AnalyzeMealRequest request) {
        return service.analyze(userId(jwt), request);
    }

    @PostMapping("/meals")
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasAuthority('NUTRITION_WRITE')")
    public SaveAiMealResponse saveMeal(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody SaveAiMealRequest request) {
        return service.saveMeal(userId(jwt), request);
    }

    private UUID userId(Jwt jwt) {
        return UUID.fromString(jwt.getSubject());
    }
}
