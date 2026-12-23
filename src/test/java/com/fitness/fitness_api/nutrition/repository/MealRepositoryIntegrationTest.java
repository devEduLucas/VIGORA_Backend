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
class MealRepositoryIntegrationTest {

    private static final String TACO_SOURCE_ID = "20000000-0000-4000-8000-000000000001";

    @Autowired
    private FoodCatalogRepository foods;

    @Autowired
    private MealRepository meals;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    @Transactional
    void persistsNutritionalSnapshotsAndKeepsMealsPrivateToTheOwner() {
        UUID ownerId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO usuarios (id, nome_completo, email, senha_hash, status)
            VALUES (UUID_TO_BIN(?), 'Meal Integration Test', ?, 'test-only-hash', 'ATIVO')
            """, ownerId.toString(), "meal-" + ownerId + "@vigora.invalid");

        String foodId = jdbc.queryForObject("""
            SELECT BIN_TO_UUID(a.id)
            FROM alimentos a
            WHERE a.fonte_nutricional_id = UUID_TO_BIN(?)
              AND EXISTS (
                  SELECT 1 FROM alimento_nutrientes an
                  JOIN nutrientes n ON n.id = an.nutriente_id
                  WHERE an.alimento_id = a.id AND n.codigo = 'ENERGY_KCAL'
              )
              AND EXISTS (
                  SELECT 1 FROM alimento_nutrientes an
                  JOIN nutrientes n ON n.id = an.nutriente_id
                  WHERE an.alimento_id = a.id AND n.codigo = 'PROTEIN_G'
              )
              AND EXISTS (
                  SELECT 1 FROM alimento_nutrientes an
                  JOIN nutrientes n ON n.id = an.nutriente_id
                  WHERE an.alimento_id = a.id AND n.codigo = 'CARBOHYDRATE_G' AND an.quantidade_por_100 >= 0
              )
              AND EXISTS (
                  SELECT 1 FROM alimento_nutrientes an
                  JOIN nutrientes n ON n.id = an.nutriente_id
                  WHERE an.alimento_id = a.id AND n.codigo = 'TOTAL_FAT_G'
              )
              AND EXISTS (
                  SELECT 1 FROM alimento_nutrientes an
                  JOIN nutrientes n ON n.id = an.nutriente_id
                  WHERE an.alimento_id = a.id AND n.codigo = 'FIBER_G'
              )
            ORDER BY a.identificador_externo
            LIMIT 1
            """, String.class, TACO_SOURCE_ID);

        FoodDetail food = foods.find(ownerId, UUID.fromString(foodId)).orElseThrow();
        FoodPortion portion = food.portions().stream().filter(FoodPortion::standard).findFirst().orElseThrow();
        BigDecimal quantity = new BigDecimal("150");
        var calculated = NutritionCalculator.calculate(food, portion, quantity, null);

        CreateMealRequest request = new CreateMealRequest(
            "Lunch integration test", "ALMOCO", Instant.parse("2026-12-23T15:00:00Z"),
            "snapshot test", List.of(new MealItemInput(food.id(), portion.id(), quantity, null))
        );
        UUID mealId = meals.create(ownerId, request, "America/Sao_Paulo",
            List.of(new MealRepository.PreparedItem(food, quantity, calculated)));

        MealDetail stored = meals.find(ownerId, mealId).orElseThrow();
        assertEquals(1, stored.items().size());
        assertEquals(calculated.missingNutrientsJson().equals("[]") ? 0 : 1, stored.incompleteNutritionItems());
        MealItem item = stored.items().getFirst();
        assertEquals(food.id(), item.foodId());
        assertEquals(food.name(), item.foodName());
        assertEquals(food.sourceVersion(), item.sourceVersion());
        assertEquals(calculated.calories(), item.caloriesKcal());
        assertEquals(calculated.protein(), item.proteinGrams());
        assertNotNull(item.missingNutrients());
        assertEquals(food.missingNutrients().stream().sorted().toList(), item.missingNutrients());
        assertTrue(meals.find(otherUserId, mealId).isEmpty());
        assertEquals(1, meals.list(ownerId, 0, 20, null, null).totalElements());
        assertEquals(0, meals.list(otherUserId, 0, 20, null, null).totalElements());
    }
}
