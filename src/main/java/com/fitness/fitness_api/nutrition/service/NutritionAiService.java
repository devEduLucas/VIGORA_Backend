package com.fitness.fitness_api.nutrition.service;

import com.fitness.fitness_api.nutrition.dto.NutritionAiDtos.*;
import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import com.fitness.fitness_api.nutrition.repository.ExternalFoodCatalogRepository;
import com.fitness.fitness_api.nutrition.repository.FoodCatalogRepository;
import com.fitness.fitness_api.shared.api.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class NutritionAiService {

    private static final Set<String> IGNORED_TOKENS = Set.of(
        "de", "da", "do", "das", "dos", "com", "sem", "ao", "aos", "uma", "um"
    );

    private final GeminiMealParser gemini;
    private final UsdaFoodDataService usda;
    private final FoodCatalogRepository foods;
    private final ExternalFoodCatalogRepository externalFoods;
    private final NutritionService nutrition;
    private final NutritionAiRateLimitService rateLimit;

    public NutritionAiService(
            GeminiMealParser gemini,
            UsdaFoodDataService usda,
            FoodCatalogRepository foods,
            ExternalFoodCatalogRepository externalFoods,
            NutritionService nutrition,
            NutritionAiRateLimitService rateLimit) {
        this.gemini = gemini;
        this.usda = usda;
        this.foods = foods;
        this.externalFoods = externalFoods;
        this.nutrition = nutrition;
        this.rateLimit = rateLimit;
    }

    public AiMealAnalysisResponse analyze(UUID userId, AnalyzeMealRequest request) {
        rateLimit.checkAllowed(userId);
        GeminiMealParser.ParsedMeal parsed = gemini.parse(request.description().trim());
        List<AiFoodItem> items = new ArrayList<>();

        for (GeminiMealParser.ParsedFood parsedFood : parsed.items()) {
            String requestedName = cleanName(parsedFood.foodName());
            if (requestedName.isBlank()) {
                continue;
            }

            List<AiFoodOption> options = findCatalogOptions(userId, requestedName);
            String resolutionMessage = null;

            if (options.isEmpty() && usda.isConfigured()) {
                options = findUsdaOptions(requestedName);
            }

            if (options.isEmpty()) {
                resolutionMessage = usda.isConfigured()
                    ? "Não encontramos uma correspondência confiável no catálogo nem na base complementar. Tente detalhar o alimento ou a marca."
                    : "Não encontramos esse alimento no catálogo TACO. A consulta complementar precisa ser configurada no backend.";
            }

            BigDecimal quantity = parsedFood.quantityGrams();
            boolean quantityEstimated = parsedFood.quantityEstimated();
            boolean needsConfirmation = quantity == null || quantity.signum() <= 0 || quantityEstimated;

            items.add(new AiFoodItem(
                requestedName,
                parsedFood.preparation(),
                parsedFood.quantityDescription(),
                quantity != null && quantity.signum() > 0 ? quantity : null,
                quantityEstimated,
                needsConfirmation,
                options,
                resolutionMessage
            ));
        }

        if (items.isEmpty()) {
            throw ApiException.badRequest(
                "NO_FOOD_ITEMS_IDENTIFIED", "Não consegui identificar alimentos nessa descrição."
            );
        }

        return new AiMealAnalysisResponse(
            parsed.mealName() == null || parsed.mealName().isBlank() ? "Refeição" : parsed.mealName().trim(),
            List.copyOf(items),
            parsed.clarificationQuestions() == null ? List.of() : parsed.clarificationQuestions()
        );
    }

    @Transactional
    public SaveAiMealResponse saveMeal(UUID userId, SaveAiMealRequest request) {
        List<MealItemInput> mealItems = new ArrayList<>();

        for (SaveAiMealItem item : request.items()) {
            UUID foodId;
            if ("CATALOGO".equals(item.source())) {
                if (item.foodId() == null || item.externalId() != null) {
                    throw ApiException.badRequest(
                        "INVALID_AI_FOOD_REFERENCE", "Selecione um alimento válido do catálogo."
                    );
                }
                foodId = item.foodId();
                foods.find(userId, foodId).orElseThrow(() ->
                    ApiException.notFound("FOOD_NOT_FOUND", "O alimento selecionado não está disponível."));
            } else if ("USDA_FDC".equals(item.source())) {
                if (item.externalId() == null || item.foodId() != null) {
                    throw ApiException.badRequest(
                        "INVALID_AI_FOOD_REFERENCE", "Selecione um alimento externo válido."
                    );
                }
                UsdaFoodDataService.FdcFood external = usda.getFood(item.externalId());
                if (external.nutrientsPer100Grams() == null || external.nutrientsPer100Grams().isEmpty()) {
                    throw ApiException.badRequest(
                        "EXTERNAL_FOOD_WITHOUT_NUTRIENTS", "A fonte externa não retornou composição nutricional utilizável."
                    );
                }
                foodId = externalFoods.findOrCreateUsdaFood(external);
            } else {
                throw ApiException.badRequest("INVALID_AI_FOOD_SOURCE", "Fonte de alimento inválida.");
            }

            mealItems.add(new MealItemInput(foodId, null, item.quantityGrams(), "G"));
        }

        CreateMealRequest mealRequest = new CreateMealRequest(
            request.name(),
            request.type(),
            request.consumedAt(),
            request.notes(),
            List.copyOf(mealItems)
        );
        return new SaveAiMealResponse(nutrition.createMeal(userId, mealRequest));
    }

    private List<AiFoodOption> findCatalogOptions(UUID userId, String foodName) {
        String searchTerm = searchTerm(foodName);
        if (searchTerm.isBlank()) {
            return List.of();
        }

        Page<FoodSummary> page = foods.search(userId, searchTerm, 0, 100);
        List<FoodSummary> ranked = page.content().stream()
            .map(food -> Map.entry(food, matchScore(food.name(), food.brand(), foodName)))
            .filter(entry -> entry.getValue() >= 55)
            .sorted(Map.Entry.<FoodSummary, Integer>comparingByValue().reversed())
            .limit(4)
            .map(Map.Entry::getKey)
            .toList();

        List<AiFoodOption> result = new ArrayList<>();
        for (FoodSummary summary : ranked) {
            foods.find(userId, summary.id())
                .map(this::toCatalogOption)
                .ifPresent(result::add);
        }
        return List.copyOf(result);
    }

    private List<AiFoodOption> findUsdaOptions(String foodName) {
        return usda.search(foodName).stream()
            .map(this::toUsdaOption)
            .toList();
    }

    private AiFoodOption toCatalogOption(FoodDetail food) {
        Map<String, BigDecimal> values = food.nutrients().stream().collect(
            Collectors.toMap(NutrientValue::code, NutrientValue::quantityPer100, (first, ignored) -> first)
        );
        return new AiFoodOption(
            "CATALOGO",
            food.id(),
            null,
            food.name(),
            food.brand(),
            food.preparation(),
            null,
            values.get("ENERGY_KCAL"),
            values.get("PROTEIN_G"),
            values.get("CARBOHYDRATE_G"),
            values.get("TOTAL_FAT_G"),
            values.get("FIBER_G"),
            values.get("SODIUM_MG"),
            food.missingNutrients(),
            food.sourceName(),
            food.sourceVersion(),
            food.attribution()
        );
    }

    private AiFoodOption toUsdaOption(UsdaFoodDataService.FdcFood food) {
        Map<String, BigDecimal> values = food.nutrientsPer100Grams();
        List<String> missing = List.of(
            "ENERGY_KCAL", "PROTEIN_G", "CARBOHYDRATE_G", "TOTAL_FAT_G", "FIBER_G", "SODIUM_MG"
        ).stream().filter(code -> values.get(code) == null).toList();

        return new AiFoodOption(
            "USDA_FDC",
            null,
            food.fdcId(),
            food.description(),
            food.brandOwner(),
            null,
            food.dataType(),
            values.get("ENERGY_KCAL"),
            values.get("PROTEIN_G"),
            values.get("CARBOHYDRATE_G"),
            values.get("TOTAL_FAT_G"),
            values.get("FIBER_G"),
            values.get("SODIUM_MG"),
            missing,
            "USDA FoodData Central",
            food.dataType(),
            "U.S. Department of Agriculture, Agricultural Research Service. FoodData Central. Dados disponibilizados sob CC0 1.0 Universal."
        );
    }

    private String searchTerm(String foodName) {
        // Search by the first ingredient token; ranking below checks the full
        // normalized name. This avoids searching only a preparation adjective
        // such as "mexido" instead of the food "ovo".
        return tokens(foodName).stream().findFirst().orElse(foodName);
    }

    private int matchScore(String candidateName, String brand, String query) {
        Set<String> expected = new HashSet<>(tokens(query));
        Set<String> actual = new HashSet<>(tokens(candidateName));
        if (expected.isEmpty() || actual.isEmpty()) {
            return 0;
        }

        long matches = expected.stream().filter(actual::contains).count();
        int tokenScore = (int) Math.round(100.0 * matches / expected.size());
        String normalizedCandidate = normalize(candidateName);
        String normalizedQuery = normalize(query);

        if (normalizedCandidate.equals(normalizedQuery)) {
            return 120;
        }
        if (normalizedCandidate.contains(normalizedQuery)) {
            return Math.max(tokenScore, 100);
        }
        if (brand != null && normalize(brand).contains(normalizedQuery)) {
            return Math.max(tokenScore, 80);
        }
        return tokenScore;
    }

    private List<String> tokens(String value) {
        return Arrays.stream(normalize(value).split("\\s+"))
            .filter(token -> token.length() > 1 && !IGNORED_TOKENS.contains(token))
            .map(this::singularizePortugueseToken)
            .toList();
    }

    private String singularizePortugueseToken(String token) {
        if (token.length() > 5 && token.endsWith("ões")) {
            return token.substring(0, token.length() - 3) + "ão";
        }
        if (token.length() > 5 && token.endsWith("ães")) {
            return token.substring(0, token.length() - 3) + "ão";
        }
        if (token.length() > 4 && token.endsWith("s") && !token.endsWith("us")) {
            return token.substring(0, token.length() - 1);
        }
        return token;
    }

    private String normalize(String value) {
        if (value == null) {
            return "";
        }
        return Normalizer.normalize(value, Normalizer.Form.NFD)
            .replaceAll("\\p{M}", "")
            .toLowerCase(Locale.ROOT)
            .replaceAll("[^a-z0-9 ]", " ")
            .replaceAll("\\s+", " ")
            .trim();
    }

    private String cleanName(String value) {
        if (value == null) {
            return "";
        }
        String cleaned = value.trim().replaceAll("\\s+", " ");
        return cleaned.length() > 180 ? cleaned.substring(0, 180) : cleaned;
    }
}
