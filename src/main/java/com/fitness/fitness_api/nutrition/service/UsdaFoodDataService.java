package com.fitness.fitness_api.nutrition.service;

import com.fitness.fitness_api.shared.api.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.databind.JsonNode;

import java.math.BigDecimal;
import java.util.*;

@Component
public class UsdaFoodDataService {

    private static final Map<Integer, String> NUTRIENT_CODES = Map.of(
        1008, "ENERGY_KCAL",
        1003, "PROTEIN_G",
        1005, "CARBOHYDRATE_G",
        1004, "TOTAL_FAT_G",
        1079, "FIBER_G",
        1093, "SODIUM_MG"
    );

    private final RestClient http;
    private final String apiKey;

    public UsdaFoodDataService(
            RestClient nutritionAiRestClient,
            @Value("${nutrition.ai.usda.api-key:}") String apiKey) {
        this.http = nutritionAiRestClient;
        this.apiKey = apiKey == null ? "" : apiKey.trim();
    }

    public boolean isConfigured() {
        return !apiKey.isBlank();
    }

    public List<FdcFood> search(String query) {
        requireConfigured();
        try {
            JsonNode response = http.post()
                .uri("https://api.nal.usda.gov/fdc/v1/foods/search?api_key={key}", apiKey)
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of(
                    "query", query,
                    "pageSize", 5,
                    "dataType", List.of("Foundation", "SR Legacy", "Survey (FNDDS)")
                ))
                .retrieve()
                .body(JsonNode.class);

            JsonNode foods = response == null ? null : response.path("foods");
            if (foods == null || !foods.isArray()) {
                return List.of();
            }

            List<FdcFood> results = new ArrayList<>();
            for (JsonNode food : foods) {
                FdcFood candidate = fromSearchResult(food);
                if (candidate != null) {
                    results.add(candidate);
                }
                if (results.size() == 5) {
                    break;
                }
            }
            return List.copyOf(results);
        } catch (RestClientException exception) {
            throw ApiException.serviceUnavailable(
                "USDA_PROVIDER_UNAVAILABLE", "Não foi possível consultar a base nutricional complementar agora."
            );
        }
    }

    public FdcFood getFood(long fdcId) {
        requireConfigured();
        if (fdcId <= 0) {
            throw ApiException.badRequest("INVALID_EXTERNAL_FOOD_ID", "Identificador externo inválido.");
        }

        try {
            JsonNode response = http.get()
                .uri("https://api.nal.usda.gov/fdc/v1/food/{fdcId}?api_key={key}", fdcId, apiKey)
                .retrieve()
                .body(JsonNode.class);

            if (response == null || response.path("fdcId").asLong(-1) != fdcId) {
                throw ApiException.notFound("EXTERNAL_FOOD_NOT_FOUND", "Alimento não encontrado na base USDA.");
            }

            Map<String, BigDecimal> nutrients = extractDetailNutrients(response.path("foodNutrients"));
            return new FdcFood(
                fdcId,
                text(response, "description"),
                text(response, "dataType"),
                text(response, "brandOwner"),
                nutrients
            );
        } catch (ApiException exception) {
            throw exception;
        } catch (RestClientException exception) {
            throw ApiException.serviceUnavailable(
                "USDA_PROVIDER_UNAVAILABLE", "Não foi possível consultar os detalhes nutricionais do alimento."
            );
        }
    }

    private FdcFood fromSearchResult(JsonNode food) {
        long id = food.path("fdcId").asLong(-1);
        String name = text(food, "description");
        if (id <= 0 || name == null || name.isBlank()) {
            return null;
        }
        return new FdcFood(
            id,
            name,
            text(food, "dataType"),
            text(food, "brandOwner"),
            extractSearchNutrients(food.path("foodNutrients"))
        );
    }

    private Map<String, BigDecimal> extractSearchNutrients(JsonNode nodes) {
        Map<String, BigDecimal> values = new HashMap<>();
        if (nodes == null || !nodes.isArray()) {
            return values;
        }
        for (JsonNode nutrient : nodes) {
            int id = nutrient.path("nutrientId").asInt(-1);
            String code = NUTRIENT_CODES.get(id);
            JsonNode value = nutrient.get("value");
            if (code != null && value != null && value.isNumber()) {
                values.put(code, value.decimalValue());
            }
        }
        return values;
    }

    private Map<String, BigDecimal> extractDetailNutrients(JsonNode nodes) {
        Map<String, BigDecimal> values = new HashMap<>();
        if (nodes == null || !nodes.isArray()) {
            return values;
        }
        for (JsonNode entry : nodes) {
            int id = entry.path("nutrient").path("id").asInt(-1);
            String code = NUTRIENT_CODES.get(id);
            JsonNode amount = entry.get("amount");
            if (code != null && amount != null && amount.isNumber()) {
                values.put(code, amount.decimalValue());
            }
        }
        return values;
    }

    private String text(JsonNode node, String field) {
        JsonNode value = node.get(field);
        return value == null || value.isNull() ? null : value.asString(null);
    }

    private void requireConfigured() {
        if (!isConfigured()) {
            throw ApiException.serviceUnavailable(
                "USDA_NOT_CONFIGURED",
                "A consulta complementar USDA ainda não foi configurada no backend."
            );
        }
    }

    public record FdcFood(
        long fdcId,
        String description,
        String dataType,
        String brandOwner,
        Map<String, BigDecimal> nutrientsPer100Grams
    ) {}
}
