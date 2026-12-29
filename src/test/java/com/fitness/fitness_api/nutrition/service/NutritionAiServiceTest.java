package com.fitness.fitness_api.nutrition.service;

import com.fitness.fitness_api.nutrition.dto.NutritionAiDtos.*;
import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import com.fitness.fitness_api.nutrition.repository.ExternalFoodCatalogRepository;
import com.fitness.fitness_api.nutrition.repository.FoodCatalogRepository;
import com.fitness.fitness_api.shared.api.ApiException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class NutritionAiServiceTest {

    @Mock private GeminiMealParser gemini;
    @Mock private UsdaFoodDataService usda;
    @Mock private FoodCatalogRepository foods;
    @Mock private ExternalFoodCatalogRepository externalFoods;
    @Mock private NutritionService nutrition;
    @Mock private NutritionAiRateLimitService rateLimit;

    @InjectMocks private NutritionAiService service;

    @Test
    void analyzeParsesMealAndDoesNotPersistIt() {
        UUID userId = UUID.randomUUID();
        when(gemini.parse("1 pão francês")).thenReturn(new GeminiMealParser.ParsedMeal(
            "Café da manhã",
            List.of(new GeminiMealParser.ParsedFood(
                "Pão francês", "assado", "1 unidade", new BigDecimal("50"), true
            )),
            List.of()
        ));
        when(foods.search(eq(userId), anyString(), eq(0), eq(100)))
            .thenReturn(new Page<>(List.of(), 0, 100, 0, 0));
        when(usda.isConfigured()).thenReturn(false);

        AiMealAnalysisResponse response = service.analyze(
            userId, new AnalyzeMealRequest("1 pão francês")
        );

        assertEquals("Café da manhã", response.suggestedMealName());
        assertEquals(1, response.items().size());
        assertEquals("Pão francês", response.items().getFirst().requestedName());
        assertTrue(response.items().getFirst().quantityEstimated());
        assertTrue(response.items().getFirst().quantityNeedsConfirmation());
        assertTrue(response.items().getFirst().options().isEmpty());
        assertNotNull(response.items().getFirst().resolutionMessage());

        verify(rateLimit).checkAllowed(userId);
        verify(nutrition, never()).createMeal(any(), any());
        verify(externalFoods, never()).findOrCreateUsdaFood(any());
    }

    @Test
    void saveMealUsesCatalogFoodAndExistingNutritionCalculationFlow() {
        UUID userId = UUID.randomUUID();
        UUID foodId = UUID.randomUUID();
        FoodDetail food = new FoodDetail(
            foodId, "Pão francês", null, "Panificados", "assado", "G", null,
            false, "Tabela Brasileira de Composição de Alimentos", "4a edição",
            "NEPA/UNICAMP — TACO",
            List.of(new NutrientValue("PROTEIN_G", "Proteínas", "g", new BigDecimal("8.0"))),
            List.of(), List.of("ENERGY_KCAL", "CARBOHYDRATE_G", "TOTAL_FAT_G", "FIBER_G")
        );
        when(foods.find(userId, foodId)).thenReturn(Optional.of(food));

        SaveAiMealRequest request = new SaveAiMealRequest(
            "Café da manhã",
            "CAFE_MANHA",
            Instant.parse("2026-12-28T10:30:00Z"),
            "Adicionado com assistência de IA",
            List.of(new SaveAiMealItem("CATALOGO", foodId, null, new BigDecimal("50")))
        );

        service.saveMeal(userId, request);

        ArgumentCaptor<CreateMealRequest> mealCaptor = ArgumentCaptor.forClass(CreateMealRequest.class);
        verify(nutrition).createMeal(eq(userId), mealCaptor.capture());
        CreateMealRequest persisted = mealCaptor.getValue();
        assertEquals("Café da manhã", persisted.name());
        assertEquals("CAFE_MANHA", persisted.type());
        assertEquals(1, persisted.items().size());
        assertEquals(foodId, persisted.items().getFirst().foodId());
        assertEquals(new BigDecimal("50"), persisted.items().getFirst().quantity());
        assertEquals("G", persisted.items().getFirst().unit());
        verify(usda, never()).getFood(anyLong());
    }

    @Test
    void saveMealReFetchesUsdaNutritionBeforeAddingExternalFood() {
        UUID userId = UUID.randomUUID();
        UUID cachedFoodId = UUID.randomUUID();
        UsdaFoodDataService.FdcFood external = new UsdaFoodDataService.FdcFood(
            123456L,
            "FoodData Central sample food",
            "Foundation",
            null,
            Map.of("PROTEIN_G", new BigDecimal("12.5"))
        );
        when(usda.getFood(123456L)).thenReturn(external);
        when(externalFoods.findOrCreateUsdaFood(external)).thenReturn(cachedFoodId);

        SaveAiMealRequest request = new SaveAiMealRequest(
            "Lanche",
            "LANCHE_MANHA",
            Instant.parse("2026-12-28T10:30:00Z"),
            null,
            List.of(new SaveAiMealItem("USDA_FDC", null, 123456L, new BigDecimal("80")))
        );

        service.saveMeal(userId, request);

        verify(usda).getFood(123456L);
        verify(externalFoods).findOrCreateUsdaFood(external);
        ArgumentCaptor<CreateMealRequest> mealCaptor = ArgumentCaptor.forClass(CreateMealRequest.class);
        verify(nutrition).createMeal(eq(userId), mealCaptor.capture());
        assertEquals(cachedFoodId, mealCaptor.getValue().items().getFirst().foodId());
        assertEquals(new BigDecimal("80"), mealCaptor.getValue().items().getFirst().quantity());
    }

    @Test
    void rejectsMismatchedCatalogReference() {
        UUID userId = UUID.randomUUID();
        SaveAiMealRequest request = new SaveAiMealRequest(
            "Lanche",
            "LANCHE_MANHA",
            Instant.parse("2026-12-28T10:30:00Z"),
            null,
            List.of(new SaveAiMealItem("CATALOGO", null, 123456L, new BigDecimal("80")))
        );

        ApiException exception = assertThrows(ApiException.class, () -> service.saveMeal(userId, request));

        assertEquals("INVALID_AI_FOOD_REFERENCE", exception.getCode());
        verify(nutrition, never()).createMeal(any(), any());
    }
}
