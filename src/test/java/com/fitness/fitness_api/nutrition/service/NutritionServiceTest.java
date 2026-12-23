package com.fitness.fitness_api.nutrition.service;

import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import com.fitness.fitness_api.nutrition.repository.FoodCatalogRepository;
import com.fitness.fitness_api.nutrition.repository.MealRepository;
import com.fitness.fitness_api.nutrition.repository.NutritionGoalRepository;
import com.fitness.fitness_api.shared.api.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NutritionServiceTest {

    @Mock private FoodCatalogRepository foods;
    @Mock private MealRepository meals;
    @Mock private NutritionGoalRepository goals;
    @InjectMocks private NutritionService service;

    @Test
    void rejectsDuplicateNutrientsBeforeCreatingOrUpdatingFood() {
        UUID user = UUID.randomUUID();
        CreateFoodRequest invalid = foodRequest("Duplicate nutrients", List.of(
            new NutrientInput("ENERGY_KCAL", new BigDecimal("100")),
            new NutrientInput("ENERGY_KCAL", new BigDecimal("120"))
        ));

        ApiException createException = assertThrows(ApiException.class,
            () -> service.createFood(user, invalid));
        ApiException updateException = assertThrows(ApiException.class,
            () -> service.updateFood(user, UUID.randomUUID(), invalid));

        assertEquals("DUPLICATE_NUTRIENT", createException.getCode());
        assertEquals("DUPLICATE_NUTRIENT", updateException.getCode());
        verify(foods, never()).createPrivate(any(), any());
        verify(foods, never()).updatePrivate(any(), any(), any());
    }

    @Test
    void rejectsMoreThanOneDefaultPortionBeforePersistence() {
        UUID user = UUID.randomUUID();
        CreateFoodRequest invalid = new CreateFoodRequest(
            "Two defaults", null, null, null, "G", null,
            List.of(new NutrientInput("ENERGY_KCAL", new BigDecimal("100"))),
            List.of(
                new PortionInput("100 g", new BigDecimal("100"), "G", new BigDecimal("100"), null, true),
                new PortionInput("200 g", new BigDecimal("200"), "G", new BigDecimal("200"), null, true)
            )
        );

        ApiException exception = assertThrows(ApiException.class, () -> service.createFood(user, invalid));

        assertEquals("MULTIPLE_DEFAULT_PORTIONS", exception.getCode());
        verify(foods, never()).createPrivate(any(), any());
    }

    @Test
    void hidesPrivateFoodsOwnedByAnotherUserDuringUpdateAndDelete() {
        UUID user = UUID.randomUUID();
        UUID foodId = UUID.randomUUID();
        CreateFoodRequest valid = foodRequest("Food", List.of(
            new NutrientInput("ENERGY_KCAL", new BigDecimal("100"))
        ));
        when(foods.updatePrivate(user, foodId, valid)).thenReturn(false);
        when(foods.softDeletePrivate(user, foodId)).thenReturn(false);

        ApiException updateException = assertThrows(ApiException.class,
            () -> service.updateFood(user, foodId, valid));
        ApiException deleteException = assertThrows(ApiException.class,
            () -> service.deleteFood(user, foodId));

        assertEquals("FOOD_NOT_FOUND", updateException.getCode());
        assertEquals("FOOD_NOT_FOUND", deleteException.getCode());
        verify(foods, never()).find(any(), any());
    }

    private CreateFoodRequest foodRequest(String name, List<NutrientInput> nutrients) {
        return new CreateFoodRequest(name, null, null, null, "G", null, nutrients, List.of());
    }
}
