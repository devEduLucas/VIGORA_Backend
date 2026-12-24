package com.fitness.fitness_api.nutrition.service;

import com.fitness.fitness_api.shared.api.ApiException;
import com.fitness.fitness_api.nutrition.exception.GoalOwnerNotFoundException;
import com.fitness.fitness_api.nutrition.exception.GoalPeriodOverlapException;
import com.fitness.fitness_api.nutrition.exception.InvalidGoalPeriodException;
import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import com.fitness.fitness_api.nutrition.repository.*;
import com.fitness.fitness_api.nutrition.repository.MealRepository.*;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;

@Service
public class NutritionService {

    private final FoodCatalogRepository foods;
    private final MealRepository meals;
    private final NutritionGoalRepository goals;

    public NutritionService(FoodCatalogRepository foods, MealRepository meals, NutritionGoalRepository goals) {
        this.foods = foods;
        this.meals = meals;
        this.goals = goals;
    }

    @Transactional(readOnly = true)
    public Page<FoodSummary> searchFoods(UUID userId, String query, int page, int size) {
        validatePage(page, size);
        return foods.search(userId, query == null ? "" : query.trim(), page, size);
    }

    @Transactional(readOnly = true)
    public FoodDetail getFood(UUID userId, UUID foodId) {
        return foods.find(userId, foodId)
            .orElseThrow(() -> ApiException.notFound("FOOD_NOT_FOUND", "Alimento não encontrado."));
    }

    @Transactional
    public FoodDetail createFood(UUID userId, CreateFoodRequest request) {
        validateFoodRequest(request);
        try {
            UUID id = foods.createPrivate(userId, request);
            return getFood(userId, id);
        } catch (DataIntegrityViolationException exception) {
            throw invalidFoodData("Não foi possível cadastrar o alimento. Verifique os nutrientes e porções informados.");
        } catch (IllegalArgumentException exception) {
            throw invalidFoodData(exception.getMessage());
        }
    }

    @Transactional
    public FoodDetail updateFood(UUID userId, UUID foodId, CreateFoodRequest request) {
        validateFoodRequest(request);
        try {
            if (!foods.updatePrivate(userId, foodId, request)) {
                throw ApiException.notFound("FOOD_NOT_FOUND", "Alimento particular não encontrado.");
            }
            return getFood(userId, foodId);
        } catch (DataIntegrityViolationException exception) {
            throw invalidFoodData("Não foi possível atualizar o alimento. Verifique os nutrientes e porções informados.");
        } catch (IllegalArgumentException exception) {
            throw invalidFoodData(exception.getMessage());
        }
    }

    @Transactional
    public void deleteFood(UUID userId, UUID foodId) {
        if (!foods.softDeletePrivate(userId, foodId)) {
            throw ApiException.notFound("FOOD_NOT_FOUND", "Alimento particular não encontrado.");
        }
    }

    @Transactional
    public MealDetail createMeal(UUID userId, CreateMealRequest request) {
        String zone = foods.userTimeZone(userId);
        List<PreparedItem> prepared = prepareMealItems(userId, request);
        UUID mealId = meals.create(userId, request, zone, prepared);
        return getMeal(userId, mealId);
    }

    @Transactional
    public MealDetail updateMeal(UUID userId, UUID mealId, CreateMealRequest request) {
        List<PreparedItem> prepared = prepareMealItems(userId, request);
        if (!meals.update(userId, mealId, request, prepared)) {
            throw ApiException.notFound("MEAL_NOT_FOUND", "Refeição não encontrada.");
        }
        return getMeal(userId, mealId);
    }

    private List<PreparedItem> prepareMealItems(UUID userId, CreateMealRequest request) {
        List<PreparedItem> prepared = new ArrayList<>();
        for (MealItemInput input : request.items()) {
            FoodDetail food = getFood(userId, input.foodId());
            FoodPortion portion = null;

            if (input.portionId() != null) {
                portion = foods.findPortion(input.foodId(), input.portionId())
                    .orElseThrow(() -> ApiException.badRequest(
                        "INVALID_FOOD_PORTION", "A porção não pertence ao alimento informado."));
            }

            try {
                var calculated = NutritionCalculator.calculate(food, portion, input.quantity(), input.unit());
                prepared.add(new PreparedItem(food, input.quantity(), calculated));
            } catch (IllegalArgumentException exception) {
                throw ApiException.badRequest("INVALID_FOOD_QUANTITY", exception.getMessage());
            }
        }
        return List.copyOf(prepared);
    }

    @Transactional(readOnly = true)
    public MealDetail getMeal(UUID userId, UUID mealId) {
        return meals.find(userId, mealId)
            .orElseThrow(() -> ApiException.notFound("MEAL_NOT_FOUND", "Refeição não encontrada."));
    }

    @Transactional(readOnly = true)
    public Page<MealSummary> listMeals(UUID userId, int page, int size, Instant from, Instant to) {
        validatePage(page, size);
        if (from != null && to != null && !to.isAfter(from)) {
            throw ApiException.badRequest("INVALID_DATE_RANGE", "O limite final precisa ser posterior ao inicial.");
        }
        return meals.list(userId, page, size, from, to);
    }

    @Transactional
    public void deleteMeal(UUID userId, UUID mealId) {
        if (!meals.delete(userId, mealId)) {
            throw ApiException.notFound("MEAL_NOT_FOUND", "Refeição não encontrada.");
        }
    }

    @Transactional
    public Goal createGoal(UUID userId, GoalRequest request) {
        validateGoalRequest(request);
        try {
            UUID id = goals.create(userId, request);
            return goals.find(userId, id).orElseThrow();
        } catch (GoalPeriodOverlapException exception) {
            throw ApiException.conflict("GOAL_PERIOD_OVERLAP", exception.getMessage());
        } catch (GoalOwnerNotFoundException exception) {
            throw ApiException.notFound("USER_NOT_FOUND", "Usuário não encontrado.");
        }
    }

    @Transactional
    public Goal updateGoal(UUID userId, UUID goalId, GoalRequest request) {
        validateGoalRequest(request);
        try {
            if (!goals.update(userId, goalId, request)) {
                throw ApiException.notFound("GOAL_NOT_FOUND", "Meta nutricional não encontrada.");
            }
            return goals.find(userId, goalId).orElseThrow();
        } catch (GoalPeriodOverlapException exception) {
            throw ApiException.conflict("GOAL_PERIOD_OVERLAP", exception.getMessage());
        } catch (GoalOwnerNotFoundException exception) {
            throw ApiException.notFound("USER_NOT_FOUND", "Usuário não encontrado.");
        }
    }

    @Transactional
    public Goal endGoal(UUID userId, UUID goalId, GoalEndRequest request) {
        Goal existing = goals.find(userId, goalId)
            .orElseThrow(() -> ApiException.notFound("GOAL_NOT_FOUND", "Meta nutricional não encontrada."));
        if (request.endsOn().isBefore(existing.startsOn())) {
            throw ApiException.badRequest("INVALID_GOAL_PERIOD",
                "A data de encerramento não pode anteceder o início da meta.");
        }
        try {
            if (!goals.close(userId, goalId, request.endsOn())) {
                throw ApiException.conflict("GOAL_END_CONFLICT",
                    "Não foi possível encerrar a meta com o período informado.");
            }
            return goals.find(userId, goalId).orElseThrow();
        } catch (GoalPeriodOverlapException exception) {
            throw ApiException.conflict("GOAL_PERIOD_OVERLAP", exception.getMessage());
        } catch (InvalidGoalPeriodException exception) {
            throw ApiException.badRequest("INVALID_GOAL_PERIOD", exception.getMessage());
        } catch (GoalOwnerNotFoundException exception) {
            throw ApiException.notFound("USER_NOT_FOUND", "Usuário não encontrado.");
        }
    }

    @Transactional(readOnly = true)
    public Goal currentGoal(UUID userId, LocalDate date) {
        String zone = foods.userTimeZone(userId);
        LocalDate effective = date == null ? LocalDate.now(ZoneId.of(zone)) : date;
        return goals.current(userId, effective).orElse(null);
    }

    @Transactional(readOnly = true)
    public DailySummary daily(UUID userId, LocalDate date) {
        String zone = foods.userTimeZone(userId);
        ZoneId zoneId = ZoneId.of(zone);
        LocalDate effective = date == null ? LocalDate.now(zoneId) : date;
        Instant from = effective.atStartOfDay(zoneId).toInstant();
        Instant to = effective.plusDays(1).atStartOfDay(zoneId).toInstant();
        DailyTotals totals = meals.totals(userId, from, to);

        return new DailySummary(effective, zone, totals.calories(), totals.protein(),
            totals.carbohydrates(), totals.fat(), totals.fiber(), totals.sodium(),
            currentGoal(userId, effective), totals.itemCount(), totals.incompleteItems());
    }

    private void validateFoodRequest(CreateFoodRequest request) {
        if (request.nutrients().stream().map(NutrientInput::code).distinct().count() != request.nutrients().size()) {
            throw ApiException.badRequest("DUPLICATE_NUTRIENT", "Cada nutriente deve aparecer uma única vez.");
        }
        if (request.portions() != null
                && request.portions().stream().filter(PortionInput::standard).count() > 1) {
            throw ApiException.badRequest("MULTIPLE_DEFAULT_PORTIONS", "Defina no máximo uma porção padrão.");
        }
        if (request.portions() != null
                && request.portions().stream().anyMatch(portion ->
                    portion.equivalentGrams() == null && portion.equivalentMl() == null)) {
            throw ApiException.badRequest("INVALID_PORTION",
                "Cada porção deve possuir equivalência em gramas ou mililitros.");
        }
    }

    private void validateGoalRequest(GoalRequest request) {
        if (request.endsOn() != null && request.endsOn().isBefore(request.startsOn())) {
            throw ApiException.badRequest("INVALID_GOAL_PERIOD",
                "A data final da meta não pode anteceder a inicial.");
        }
        if (request.caloriesKcal() == null && request.proteinGrams() == null
                && request.carbohydrateGrams() == null && request.fatGrams() == null
                && request.fiberGrams() == null) {
            throw ApiException.badRequest("EMPTY_GOAL", "Informe pelo menos um valor de meta.");
        }
    }

    private void validatePage(int page, int size) {
        if (page < 0 || page > 1_000_000 || size < 1 || size > 100) {
            throw ApiException.badRequest("INVALID_PAGE", "Parâmetros de paginação inválidos.");
        }
    }

    private ApiException invalidFoodData(String message) {
        return ApiException.badRequest("INVALID_FOOD_DATA", message);
    }
}
