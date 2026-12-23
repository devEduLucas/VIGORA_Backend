package com.fitness.fitness_api.nutrition.service;

import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class NutritionCalculatorTest {
    private FoodDetail food(String base, BigDecimal density) {
        return new FoodDetail(UUID.randomUUID(), "Rice", null, null, null, base, density, false, "TACO",
            "TACO 4a edição", null, List.of(
                new NutrientValue("ENERGY_KCAL", "Energy", "kcal", new BigDecimal("130")),
                new NutrientValue("PROTEIN_G", "Protein", "g", new BigDecimal("2.5")),
                new NutrientValue("CARBOHYDRATE_G", "Carbs", "g", new BigDecimal("28")),
                new NutrientValue("TOTAL_FAT_G", "Fat", "g", new BigDecimal("0.2")),
                new NutrientValue("FIBER_G", "Fiber", "g", new BigDecimal("1.6")),
                new NutrientValue("SODIUM_MG", "Sodium", "mg", new BigDecimal("1"))
            ), List.of(), List.of());
    }

    @Test void calculatesNutrientsForGramsOnGramBasedFood() {
        var result = NutritionCalculator.calculate(food("G", null), null, new BigDecimal("150"), "G");
        assertEquals(new BigDecimal("195.000"), result.calories());
        assertEquals(new BigDecimal("3.750"), result.protein());
        assertEquals("[]", result.missingNutrientsJson());
    }

    @Test void keepsMissingNutrientsNullInsteadOfPretendingTheyAreZero() {
        FoodDetail food = new FoodDetail(UUID.randomUUID(), "Food", null, null, null, "G", null, false,
            "TACO", "4a edição", null,
            List.of(new NutrientValue("ENERGY_KCAL", "Energy", "kcal", new BigDecimal("100")),
                    new NutrientValue("PROTEIN_G", "Protein", "g", new BigDecimal("2"))),
            List.of(), List.of("CARBOHYDRATE_G", "FIBER_G", "TOTAL_FAT_G"));
        var result = NutritionCalculator.calculate(food, null, new BigDecimal("100"), "G");
        assertEquals(new BigDecimal("100.000"), result.calories());
        assertEquals(new BigDecimal("2.000"), result.protein());
        assertNull(result.carbs());
        assertNull(result.fat());
        assertNull(result.fiber());
        assertTrue(result.missingNutrientsJson().contains("FIBER_G"));
    }

    @Test void zeroIsDifferentFromMissingData() {
        FoodDetail food = new FoodDetail(UUID.randomUUID(), "Food", null, null, null, "G", null, false,
            "TACO", "4a edição", null,
            List.of(new NutrientValue("ENERGY_KCAL", "Energy", "kcal", BigDecimal.ZERO),
                    new NutrientValue("PROTEIN_G", "Protein", "g", BigDecimal.ZERO)),
            List.of(), List.of("CARBOHYDRATE_G"));
        var result = NutritionCalculator.calculate(food, null, new BigDecimal("100"), "G");
        assertEquals(new BigDecimal("0.000"), result.calories());
        assertNull(result.carbs());
    }

    @Test void treatsNegativeTacoCarbohydrateArtifactAsUnknownForConsumption() {
        FoodDetail food = new FoodDetail(UUID.randomUUID(), "Source row", null, null, null, "G", null, false,
            "TACO", "4a edição", null,
            List.of(new NutrientValue("ENERGY_KCAL", "Energy", "kcal", new BigDecimal("50")),
                    new NutrientValue("CARBOHYDRATE_G", "Carbs", "g", new BigDecimal("-0.0267"))),
            List.of(), List.of());
        var result = NutritionCalculator.calculate(food, null, new BigDecimal("100"), "G");
        assertNull(result.carbs());
        assertTrue(result.missingNutrientsJson().contains("CARBOHYDRATE_G"));
    }

    @Test void convertsMlToGramsOnlyWhenDensityExists() {
        assertEquals(new BigDecimal("200.000"),
            NutritionCalculator.calculate(food("G", new BigDecimal("1.0")), null, new BigDecimal("200"), "ML").grams());
        assertThrows(IllegalArgumentException.class,
            () -> NutritionCalculator.calculate(food("G", null), null, new BigDecimal("200"), "ML"));
    }

    @Test void convertsGramsToMlForMlBasedFoodWhenDensityExists() {
        var result = NutritionCalculator.calculate(food("ML", new BigDecimal("0.8")), null, new BigDecimal("80"), "G");
        assertEquals(new BigDecimal("100.000"), result.milliliters());
    }

    @Test void rejectsNonPositiveQuantity() {
        assertThrows(IllegalArgumentException.class,
            () -> NutritionCalculator.calculate(food("G", null), null, BigDecimal.ZERO, "G"));
    }

    @Test void scalesFoodSpecificServingEquivalence() {
        FoodPortion portion = new FoodPortion(UUID.randomUUID(), "Cup", new BigDecimal("1"),
            "XICARA", new BigDecimal("160"), null, true);
        var result = NutritionCalculator.calculate(food("G", null), portion, new BigDecimal("0.5"), null);
        assertEquals(new BigDecimal("104.000"), result.calories());
    }
}
