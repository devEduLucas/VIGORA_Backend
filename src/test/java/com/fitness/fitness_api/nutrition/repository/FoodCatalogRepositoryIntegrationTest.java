package com.fitness.fitness_api.nutrition.repository;

import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class FoodCatalogRepositoryIntegrationTest {

    private static final String TACO_SOURCE_ID = "20000000-0000-4000-8000-000000000001";

    @Autowired
    private FoodCatalogRepository repository;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void exposesCompleteOfficialCatalogWithStablePaginationAndPortion() {
        UUID anonymousUser = UUID.randomUUID();

        Page<FoodSummary> firstPage = repository.search(anonymousUser, "", 0, 20);
        Page<FoodSummary> secondPage = repository.search(anonymousUser, "", 1, 20);

        assertEquals(597, firstPage.totalElements());
        assertEquals(20, firstPage.content().size());
        assertEquals(20, secondPage.content().size());
        assertNotEquals(firstPage.content().get(0).id(), secondPage.content().get(0).id());
        assertFalse(firstPage.content().get(0).custom());
        assertEquals("Tabela Brasileira de Composição de Alimentos", firstPage.content().get(0).sourceName());

        FoodDetail detail = repository.find(anonymousUser, firstPage.content().get(0).id()).orElseThrow();
        assertEquals("G", detail.baseMeasure());
        assertEquals("Tabela Brasileira de Composição de Alimentos", detail.sourceName());
        assertTrue(detail.sourceVersion().contains("TACO 4"));
        assertTrue(detail.attribution().contains("NEPA/UNICAMP"));
        assertFalse(detail.portions().isEmpty());
        assertTrue(detail.portions().stream().anyMatch(portion ->
            portion.standard()
                && new BigDecimal("100").compareTo(portion.equivalentGrams()) == 0
                && "G".equals(portion.referenceUnit())
        ));
    }

    @Test
    void preservesMissingValuesAsMissingInsteadOfSynthesizingZeros() {
        String foodId = jdbc.queryForObject("""
            SELECT BIN_TO_UUID(a.id)
            FROM alimentos a
            WHERE a.fonte_nutricional_id = UUID_TO_BIN(?)
              AND NOT EXISTS (
                  SELECT 1 FROM alimento_nutrientes an
                  JOIN nutrientes n ON n.id = an.nutriente_id
                  WHERE an.alimento_id = a.id AND n.codigo = 'ENERGY_KCAL'
              )
            ORDER BY a.identificador_externo
            LIMIT 1
            """, String.class, TACO_SOURCE_ID);

        FoodDetail food = repository.find(UUID.randomUUID(), UUID.fromString(foodId)).orElseThrow();

        assertTrue(food.missingNutrients().contains("ENERGY_KCAL"));
        assertFalse(food.nutrients().stream().anyMatch(n -> "ENERGY_KCAL".equals(n.code())));
    }

    @Test
    @Transactional
    void privateFoodsAreVisibleOnlyToTheirOwner() {
        UUID ownerId = UUID.randomUUID();
        UUID otherUserId = UUID.randomUUID();

        jdbc.update("""
            INSERT INTO usuarios (id, nome_completo, email, senha_hash, status)
            VALUES (UUID_TO_BIN(?), 'Nutrition Integration Test', ?, 'test-only-hash', 'ATIVO')
            """, ownerId.toString(), "nutrition-" + ownerId + "@vigora.invalid");

        CreateFoodRequest request = new CreateFoodRequest(
            "Private integration food", null, "TESTE", null, "G", null,
            List.of(new NutrientInput("ENERGY_KCAL", new BigDecimal("100"))),
            List.of(new PortionInput("100 g", new BigDecimal("100"), "G",
                new BigDecimal("100"), null, true))
        );

        UUID foodId = repository.createPrivate(ownerId, request);

        assertTrue(repository.find(ownerId, foodId).orElseThrow().custom());
        assertTrue(repository.find(otherUserId, foodId).isEmpty());
        assertEquals(1, repository.search(ownerId, "Private integration food", 0, 10).totalElements());
        assertEquals(0, repository.search(otherUserId, "Private integration food", 0, 10).totalElements());
    }
}
