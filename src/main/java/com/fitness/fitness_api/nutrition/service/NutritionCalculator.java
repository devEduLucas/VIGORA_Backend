package com.fitness.fitness_api.nutrition.service;

import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;

public final class NutritionCalculator {
    private static final Set<String> AGGREGATED_CODES = Set.of(
        "ENERGY_KCAL", "PROTEIN_G", "CARBOHYDRATE_G", "TOTAL_FAT_G", "FIBER_G", "SODIUM_MG"
    );

    private NutritionCalculator() {}

    public static Calculated calculate(FoodDetail food, FoodPortion portion, BigDecimal quantity, String unit) {
        if (quantity == null || quantity.signum() <= 0) {
            throw new IllegalArgumentException("A quantidade consumida deve ser maior que zero.");
        }

        BigDecimal grams = null;
        BigDecimal milliliters = null;
        String storedUnit = unit;

        if (portion != null) {
            BigDecimal factor = quantity.divide(portion.referenceQuantity(), 10, RoundingMode.HALF_UP);
            grams = portion.equivalentGrams() == null ? null : portion.equivalentGrams().multiply(factor);
            milliliters = portion.equivalentMl() == null ? null : portion.equivalentMl().multiply(factor);
            storedUnit = portion.referenceUnit();
        } else if ("G".equals(unit)) {
            grams = quantity;
        } else if ("ML".equals(unit)) {
            milliliters = quantity;
        } else {
            throw new IllegalArgumentException("Informe a unidade G/ML ou selecione uma porção cadastrada.");
        }

        BigDecimal baseQuantity;
        if ("G".equals(food.baseMeasure())) {
            if (grams == null) {
                if (milliliters == null || food.densityGramsPerMl() == null) {
                    throw new IllegalArgumentException("Não é possível converter volume em gramas sem densidade validada.");
                }
                grams = milliliters.multiply(food.densityGramsPerMl());
            }
            baseQuantity = grams;
        } else if ("ML".equals(food.baseMeasure())) {
            if (milliliters == null) {
                if (grams == null || food.densityGramsPerMl() == null) {
                    throw new IllegalArgumentException("Não é possível converter massa em volume sem densidade validada.");
                }
                milliliters = grams.divide(food.densityGramsPerMl(), 6, RoundingMode.HALF_UP);
            }
            baseQuantity = milliliters;
        } else {
            throw new IllegalArgumentException("Base nutricional do alimento inválida.");
        }

        Map<String, BigDecimal> values = new HashMap<>();
        for (NutrientValue nutrient : food.nutrients()) {
            values.put(nutrient.code(), nutrient.quantityPer100());
        }

        BigDecimal factor = baseQuantity.divide(new BigDecimal("100"), 10, RoundingMode.HALF_UP);
        BigDecimal calories = scaled(values.get("ENERGY_KCAL"), factor);
        BigDecimal protein = scaled(values.get("PROTEIN_G"), factor);
        BigDecimal rawCarbohydrates = values.get("CARBOHYDRATE_G");
        boolean invalidSourceCarbohydrates = rawCarbohydrates != null && rawCarbohydrates.signum() < 0;
        BigDecimal carbohydrates = invalidSourceCarbohydrates ? null : scaled(rawCarbohydrates, factor);
        BigDecimal fat = scaled(values.get("TOTAL_FAT_G"), factor);
        BigDecimal fiber = scaled(values.get("FIBER_G"), factor);
        BigDecimal sodium = scaled(values.get("SODIUM_MG"), factor);

        TreeMap<String, BigDecimal> extras = new TreeMap<>();
        values.forEach((code, value) -> {
            if (!AGGREGATED_CODES.contains(code) && value != null) {
                extras.put(code, scaled(value, factor));
            }
        });

        List<String> missing = new ArrayList<>(food.missingNutrients() == null ? List.of() : food.missingNutrients());
        if (invalidSourceCarbohydrates && !missing.contains("CARBOHYDRATE_G")) {
            missing.add("CARBOHYDRATE_G");
        }
        return new Calculated(
            round(grams), round(milliliters), calories, protein, carbohydrates, fat, fiber, sodium,
            extras.isEmpty() ? null : toJsonObject(extras),
            missing.isEmpty() ? "[]" : toJsonArray(missing),
            storedUnit, baseQuantity
        );
    }

    private static BigDecimal scaled(BigDecimal value, BigDecimal factor) {
        return value == null ? null : value.multiply(factor).setScale(3, RoundingMode.HALF_UP);
    }

    private static BigDecimal round(BigDecimal value) {
        return value == null ? null : value.setScale(3, RoundingMode.HALF_UP);
    }

    private static String toJsonObject(Map<String, BigDecimal> values) {
        StringJoiner json = new StringJoiner(",", "{", "}");
        values.forEach((key, value) -> json.add("\"" + key + "\":" + value.toPlainString()));
        return json.toString();
    }

    private static String toJsonArray(List<String> values) {
        StringJoiner json = new StringJoiner(",", "[", "]");
        values.stream().sorted().forEach(value -> json.add("\"" + value + "\""));
        return json.toString();
    }

    public record Calculated(
        BigDecimal grams, BigDecimal milliliters, BigDecimal calories, BigDecimal protein, BigDecimal carbs,
        BigDecimal fat, BigDecimal fiber, BigDecimal sodium, String otherNutrients, String missingNutrientsJson,
        String unit, BigDecimal baseQuantity
    ) {}
}
