package com.fitness.fitness_api.nutrition.repository;

import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import com.fitness.fitness_api.nutrition.service.NutritionCalculator;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class PrivateFoodLifecycleIntegrationTest {

    @Autowired private FoodCatalogRepository foods;
    @Autowired private MealRepository meals;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @Transactional
    void privateFoodCanBeUpdatedAndSoftDeletedWithoutChangingHistoricalMealSnapshots() {
        UUID owner = createUser("food-owner");
        UUID other = createUser("food-other");

        CreateFoodRequest originalRequest = foodRequest("Private oats", "100", "10");
        UUID foodId = foods.createPrivate(owner, originalRequest);
        FoodDetail originalFood = foods.find(owner, foodId).orElseThrow();
        assertTrue(originalFood.custom());
        assertTrue(foods.find(other, foodId).isEmpty());

        FoodPortion portion = originalFood.portions().getFirst();
        var calculated = NutritionCalculator.calculate(
            originalFood, portion, new BigDecimal("100"), null);
        UUID mealId = meals.create(owner,
            new CreateMealRequest("Breakfast", "CAFE_MANHA",
                Instant.parse("2026-12-23T11:00:00Z"), null,
                List.of(new MealItemInput(foodId, portion.id(), new BigDecimal("100"), null))),
            "America/Sao_Paulo",
            List.of(new MealRepository.PreparedItem(originalFood, new BigDecimal("100"), calculated)));

        CreateFoodRequest updateRequest = foodRequest("Private oats updated", "250", "20");
        assertFalse(foods.updatePrivate(other, foodId, updateRequest));
        assertTrue(foods.updatePrivate(owner, foodId, updateRequest));

        FoodDetail updatedFood = foods.find(owner, foodId).orElseThrow();
        assertEquals("Private oats updated", updatedFood.name());
        assertEquals(0, new BigDecimal("250").compareTo(updatedFood.nutrients().stream()
            .filter(n -> "ENERGY_KCAL".equals(n.code())).findFirst().orElseThrow().quantityPer100()));

        UUID updatedPortionId = updatedFood.portions().getFirst().id();
        assertTrue(foods.updatePrivate(owner, foodId, updateRequest));
        FoodDetail repeatedUpdate = foods.find(owner, foodId).orElseThrow();
        assertEquals(updatedPortionId, repeatedUpdate.portions().getFirst().id(),
            "An identical food PUT must preserve the existing portion identity.");

        MealDetail historicalMeal = meals.find(owner, mealId).orElseThrow();
        assertEquals("Private oats", historicalMeal.items().getFirst().foodName());
        assertEquals(new BigDecimal("100.000"), historicalMeal.items().getFirst().caloriesKcal());

        assertFalse(foods.softDeletePrivate(other, foodId));
        assertTrue(foods.softDeletePrivate(owner, foodId));
        assertTrue(foods.find(owner, foodId).isEmpty());
        assertTrue(foods.search(owner, "Private oats", 0, 20).content().isEmpty());

        // A soft-deleted food is hidden from current catalog queries, but meal snapshots are immutable.
        MealDetail mealAfterFoodDelete = meals.find(owner, mealId).orElseThrow();
        assertEquals("Private oats", mealAfterFoodDelete.items().getFirst().foodName());
        assertEquals(new BigDecimal("100.000"), mealAfterFoodDelete.items().getFirst().caloriesKcal());
        assertFalse(foods.softDeletePrivate(owner, foodId));
    }

    private UUID createUser(String prefix) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO usuarios (id, nome_completo, email, senha_hash, status)
            VALUES (UUID_TO_BIN(?), 'Private Food Test', ?, 'integration-test-hash', 'ATIVO')
            """, id.toString(), prefix + "-" + id + "@vigora.invalid");
        return id;
    }

    private CreateFoodRequest foodRequest(String name, String calories, String protein) {
        return new CreateFoodRequest(name, "VIGORA test brand", "CEREAIS", "COZIDO", "G", null,
            List.of(
                new NutrientInput("ENERGY_KCAL", new BigDecimal(calories)),
                new NutrientInput("PROTEIN_G", new BigDecimal(protein)),
                new NutrientInput("CARBOHYDRATE_G", new BigDecimal("60")),
                new NutrientInput("TOTAL_FAT_G", new BigDecimal("5")),
                new NutrientInput("FIBER_G", new BigDecimal("8")),
                new NutrientInput("SODIUM_MG", new BigDecimal("10"))
            ),
            List.of(new PortionInput("100 g", new BigDecimal("100"), "G",
                new BigDecimal("100"), null, true)));
    }
}
