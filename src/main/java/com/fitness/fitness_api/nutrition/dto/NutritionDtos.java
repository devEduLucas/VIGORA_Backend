package com.fitness.fitness_api.nutrition.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public final class NutritionDtos {
    private NutritionDtos() {}

    public record Page<T>(List<T> content, int page, int size, long totalElements, int totalPages) {}

    public record NutrientInput(
        @NotBlank @Pattern(regexp = "[A-Z0-9_]{2,50}") String code,
        @NotNull @DecimalMin("0.0") @Digits(integer = 8, fraction = 4) BigDecimal quantityPer100
    ) {}

    public record PortionInput(
        @NotBlank @Size(max = 100) String name,
        @NotNull @DecimalMin("0.001") @Digits(integer = 7, fraction = 3) BigDecimal referenceQuantity,
        @NotBlank @Size(max = 30) String referenceUnit,
        @DecimalMin("0.001") @Digits(integer = 7, fraction = 3) BigDecimal equivalentGrams,
        @DecimalMin("0.001") @Digits(integer = 7, fraction = 3) BigDecimal equivalentMl,
        boolean standard
    ) {}

    public record CreateFoodRequest(
        @NotBlank @Size(max = 180) String name,
        @Size(max = 120) String brand,
        @Size(max = 80) String category,
        @Size(max = 120) String preparation,
        @NotBlank @Pattern(regexp = "G|ML") String baseMeasure,
        @DecimalMin("0.00001") @Digits(integer = 4, fraction = 5) BigDecimal densityGramsPerMl,
        @NotEmpty @Size(max = 49) List<@NotNull @Valid NutrientInput> nutrients,
        @Size(max = 30) List<@NotNull @Valid PortionInput> portions
    ) {}

    public record FoodSummary(UUID id, String name, String brand, String category, String preparation,
                              String baseMeasure, boolean custom, String sourceName) {}
    public record NutrientValue(String code, String name, String unit, BigDecimal quantityPer100) {}
    public record FoodPortion(UUID id, String name, BigDecimal referenceQuantity, String referenceUnit,
                              BigDecimal equivalentGrams, BigDecimal equivalentMl, boolean standard) {}
    public record FoodDetail(UUID id, String name, String brand, String category, String preparation,
                             String baseMeasure, BigDecimal densityGramsPerMl, boolean custom, String sourceName,
                             String sourceVersion, String attribution, List<NutrientValue> nutrients,
                             List<FoodPortion> portions, List<String> missingNutrients) {}

    public record MealItemInput(@NotNull UUID foodId, UUID portionId,
                                @NotNull @DecimalMin("0.001") @Digits(integer = 7, fraction = 3) BigDecimal quantity,
                                @Pattern(regexp = "G|ML") String unit) {}
    public record CreateMealRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Pattern(regexp = "CAFE_MANHA|LANCHE_MANHA|ALMOCO|LANCHE_TARDE|JANTAR|CEIA|OUTRA") String type,
        @NotNull Instant consumedAt, @Size(max = 600) String notes,
        @NotEmpty @Size(max = 50) List<@NotNull @Valid MealItemInput> items
    ) {}

    public record MealItem(UUID id, UUID foodId, String foodName, String brand, BigDecimal quantity, String unit,
                           BigDecimal grams, BigDecimal milliliters, BigDecimal caloriesKcal, BigDecimal proteinGrams,
                           BigDecimal carbohydrateGrams, BigDecimal fatGrams, BigDecimal fiberGrams, BigDecimal sodiumMg,
                           String otherNutrients, List<String> missingNutrients, String sourceName, String sourceVersion) {}
    public record MealSummary(UUID id, String name, String type, Instant consumedAt, int itemCount,
                              BigDecimal caloriesKcal, int incompleteNutritionItems) {}
    public record MealDetail(UUID id, String name, String type, Instant consumedAt, String timeZone, String notes,
                             List<MealItem> items, BigDecimal caloriesKcal, BigDecimal proteinGrams,
                             BigDecimal carbohydrateGrams, BigDecimal fatGrams, BigDecimal fiberGrams,
                             int incompleteNutritionItems) {}

    public record GoalEndRequest(@NotNull LocalDate endsOn) {}

    public record GoalRequest(
        @DecimalMin("0.0") @Digits(integer = 7, fraction = 2) BigDecimal caloriesKcal,
        @DecimalMin("0.0") @Digits(integer = 6, fraction = 2) BigDecimal proteinGrams,
        @DecimalMin("0.0") @Digits(integer = 6, fraction = 2) BigDecimal carbohydrateGrams,
        @DecimalMin("0.0") @Digits(integer = 6, fraction = 2) BigDecimal fatGrams,
        @DecimalMin("0.0") @Digits(integer = 6, fraction = 2) BigDecimal fiberGrams,
        @NotNull LocalDate startsOn, LocalDate endsOn,
        @Pattern(regexp = "USUARIO|PROFISSIONAL|CALCULO_SISTEMA") String source,
        @Size(max = 500) String notes
    ) {}
    public record Goal(UUID id, BigDecimal caloriesKcal, BigDecimal proteinGrams, BigDecimal carbohydrateGrams,
                       BigDecimal fatGrams, BigDecimal fiberGrams, String source, LocalDate startsOn,
                       LocalDate endsOn, String notes) {}
    public record DailySummary(LocalDate date, String timeZone, BigDecimal caloriesKcal, BigDecimal proteinGrams,
                               BigDecimal carbohydrateGrams, BigDecimal fatGrams, BigDecimal fiberGrams,
                               BigDecimal sodiumMg, Goal goal, int itemCount, int incompleteNutritionItems) {}
}
