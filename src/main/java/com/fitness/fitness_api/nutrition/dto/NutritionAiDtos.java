package com.fitness.fitness_api.nutrition.dto;

import com.fitness.fitness_api.nutrition.dto.NutritionDtos.MealDetail;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class NutritionAiDtos {
    private NutritionAiDtos() {}

    public record AnalyzeMealRequest(
        @NotBlank @Size(max = 500) String description
    ) {}

    public record SaveAiMealRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Pattern(regexp = "CAFE_MANHA|LANCHE_MANHA|ALMOCO|LANCHE_TARDE|JANTAR|CEIA|OUTRA") String type,
        @NotNull Instant consumedAt,
        @Size(max = 600) String notes,
        @NotEmpty @Size(max = 30) List<@NotNull @Valid SaveAiMealItem> items
    ) {}

    public record SaveAiMealItem(
        @NotBlank @Pattern(regexp = "CATALOGO|USDA_FDC") String source,
        UUID foodId,
        @Positive @Max(100000000) Long externalId,
        @NotNull @DecimalMin("0.001") @DecimalMax("10000.000") @Digits(integer = 5, fraction = 3)
        BigDecimal quantityGrams
    ) {}

    public record AiMealAnalysisResponse(
        String suggestedMealName,
        List<AiFoodItem> items,
        List<String> clarificationQuestions
    ) {}

    public record AiFoodItem(
        String requestedName,
        String preparation,
        String quantityDescription,
        BigDecimal suggestedQuantityGrams,
        boolean quantityEstimated,
        boolean quantityNeedsConfirmation,
        List<AiFoodOption> options,
        String resolutionMessage
    ) {}

    public record AiFoodOption(
        String source,
        UUID foodId,
        Long externalId,
        String name,
        String brand,
        String preparation,
        String dataType,
        BigDecimal caloriesPer100Grams,
        BigDecimal proteinPer100Grams,
        BigDecimal carbohydratePer100Grams,
        BigDecimal fatPer100Grams,
        BigDecimal fiberPer100Grams,
        BigDecimal sodiumMgPer100Grams,
        List<String> missingNutrients,
        String sourceName,
        String sourceVersion,
        String attribution
    ) {}

    public record SaveAiMealResponse(MealDetail meal) {}
}
