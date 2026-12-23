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
class MealEditingIntegrationTest {

    @Autowired private FoodCatalogRepository foods;
    @Autowired private MealRepository meals;
    @Autowired private JdbcTemplate jdbc;

    @Test
    @Transactional
    void ownerCanEditMealAndReplaceItemsAtomicallyButAnotherUserCannot() {
        UUID owner = createUser("meal-edit-owner");
        UUID other = createUser("meal-edit-other");
        FoodDetail food = foods.find(owner, foods.createPrivate(owner, foodRequest("Meal food", "120")))
            .orElseThrow();
        FoodPortion portion = food.portions().getFirst();

        CreateMealRequest original = meal("Breakfast", "CAFE_MANHA",
            Instant.parse("2026-12-23T10:00:00Z"), "Original", food.id(), portion.id(), "100");
        MealRepository.PreparedItem originalItem = prepared(food, portion, "100");
        UUID mealId = meals.create(owner, original, "America/Sao_Paulo", List.of(originalItem));

        CreateMealRequest update = meal("Late breakfast", "LANCHE_MANHA",
            Instant.parse("2026-12-23T11:30:00Z"), "Edited notes", food.id(), portion.id(), "200");
        MealRepository.PreparedItem updatedItem = prepared(food, portion, "200");

        assertFalse(meals.update(other, mealId, update, List.of(updatedItem)));
        assertEquals("Breakfast", meals.find(owner, mealId).orElseThrow().name());

        assertTrue(meals.update(owner, mealId, update, List.of(updatedItem)));

        MealDetail edited = meals.find(owner, mealId).orElseThrow();
        assertEquals("Late breakfast", edited.name());
        assertEquals("LANCHE_MANHA", edited.type());
        assertEquals(Instant.parse("2026-12-23T11:30:00Z"), edited.consumedAt());
        assertEquals("America/Sao_Paulo", edited.timeZone());
        assertEquals("Edited notes", edited.notes());
        assertEquals(1, edited.items().size());
        assertEquals(new BigDecimal("200.000"), edited.items().getFirst().quantity());
        assertEquals(new BigDecimal("240.000"), edited.caloriesKcal());

        UUID originalEditedItemId = edited.items().getFirst().id();
        assertTrue(meals.update(owner, mealId, update, List.of(updatedItem)));
        MealDetail repeated = meals.find(owner, mealId).orElseThrow();
        assertEquals(originalEditedItemId, repeated.items().getFirst().id(),
            "An identical PUT must preserve item identities instead of replacing snapshots.");

        assertTrue(meals.find(other, mealId).isEmpty());
    }

    private MealRepository.PreparedItem prepared(FoodDetail food, FoodPortion portion, String quantity) {
        BigDecimal q = new BigDecimal(quantity);
        var calculated = NutritionCalculator.calculate(food, portion, q, null);
        return new MealRepository.PreparedItem(food, q, calculated);
    }

    private CreateMealRequest meal(
            String name, String type, Instant consumedAt, String notes, UUID foodId, UUID portionId, String quantity) {
        return new CreateMealRequest(name, type, consumedAt, notes,
            List.of(new MealItemInput(foodId, portionId, new BigDecimal(quantity), null)));
    }

    private CreateFoodRequest foodRequest(String name, String calories) {
        return new CreateFoodRequest(name, null, "TESTE", "COZIDO", "G", null,
            List.of(
                new NutrientInput("ENERGY_KCAL", new BigDecimal(calories)),
                new NutrientInput("PROTEIN_G", new BigDecimal("10")),
                new NutrientInput("CARBOHYDRATE_G", new BigDecimal("20")),
                new NutrientInput("TOTAL_FAT_G", new BigDecimal("5")),
                new NutrientInput("FIBER_G", new BigDecimal("2")),
                new NutrientInput("SODIUM_MG", new BigDecimal("10"))
            ),
            List.of(new PortionInput("100 g", new BigDecimal("100"), "G",
                new BigDecimal("100"), null, true)));
    }

    private UUID createUser(String prefix) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO usuarios (id, nome_completo, email, senha_hash, status)
            VALUES (UUID_TO_BIN(?), 'Meal Editing Test', ?, 'integration-test-hash', 'ATIVO')
            """, id.toString(), prefix + "-" + id + "@vigora.invalid");
        return id;
    }
}
