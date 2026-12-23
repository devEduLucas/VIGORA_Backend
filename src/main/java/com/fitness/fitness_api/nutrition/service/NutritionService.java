package com.fitness.fitness_api.nutrition.service;
import com.fitness.fitness_api.shared.api.ApiException;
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
 private final FoodCatalogRepository foods;private final MealRepository meals;private final NutritionGoalRepository goals;
 public NutritionService(FoodCatalogRepository foods,MealRepository meals,NutritionGoalRepository goals){this.foods=foods;this.meals=meals;this.goals=goals;}
 @Transactional(readOnly=true) public Page<FoodSummary> searchFoods(UUID u,String q,int p,int s){page(p,s);return foods.search(u,q==null?"":q.trim(),p,s);}
 @Transactional(readOnly=true) public FoodDetail getFood(UUID u,UUID id){return foods.find(u,id).orElseThrow(()->ApiException.notFound("FOOD_NOT_FOUND","Alimento não encontrado."));}
 @Transactional public FoodDetail createFood(UUID u,CreateFoodRequest r){
  if(r.nutrients().stream().map(NutrientInput::code).distinct().count()!=r.nutrients().size())throw ApiException.badRequest("DUPLICATE_NUTRIENT","Cada nutriente deve aparecer uma única vez.");
  Set<String> required=Set.of("ENERGY_KCAL","PROTEIN_G","CARBOHYDRATE_G","TOTAL_FAT_G","FIBER_G");
  Set<String> supplied=new HashSet<>();r.nutrients().forEach(n->supplied.add(n.code()));
  if(!supplied.containsAll(required))throw ApiException.badRequest("MISSING_REQUIRED_NUTRIENTS","Informe energia, proteínas, carboidratos, gorduras totais e fibras por 100 g/ml.");
  if(r.portions()!=null&&r.portions().stream().filter(PortionInput::standard).count()>1)throw ApiException.badRequest("MULTIPLE_DEFAULT_PORTIONS","Defina no máximo uma porção padrão.");
  if(r.portions()!=null&&r.portions().stream().anyMatch(p->p.equivalentGrams()==null&&p.equivalentMl()==null))throw ApiException.badRequest("INVALID_PORTION","Cada porção deve possuir equivalência em gramas ou mililitros.");
  try{UUID id=foods.createPrivate(u,r);return getFood(u,id);}catch(DataIntegrityViolationException ex){throw ApiException.badRequest("INVALID_FOOD_DATA","Não foi possível cadastrar o alimento. Verifique os nutrientes e porções informados.");}
  catch(IllegalArgumentException ex){throw ApiException.badRequest("INVALID_FOOD_DATA",ex.getMessage());}
 }
 @Transactional public MealDetail createMeal(UUID u,CreateMealRequest r){
  String zone=foods.userTimeZone(u);List<PreparedItem> prepared=new ArrayList<>();
  for(MealItemInput i:r.items()){
   FoodDetail food=getFood(u,i.foodId());FoodPortion portion=null;
   if(i.portionId()!=null){portion=foods.findPortion(i.foodId(),i.portionId()).orElseThrow(()->ApiException.badRequest("INVALID_FOOD_PORTION","A porção não pertence ao alimento informado."));}
   try{var calculated=NutritionCalculator.calculate(food,portion,i.quantity(),i.unit());prepared.add(new PreparedItem(food,i.quantity(),calculated));}
   catch(IllegalArgumentException ex){throw ApiException.badRequest("INVALID_FOOD_QUANTITY",ex.getMessage());}
  }
  UUID id=meals.create(u,r,zone,prepared);return getMeal(u,id);
 }
 @Transactional(readOnly=true) public MealDetail getMeal(UUID u,UUID id){return meals.find(u,id).orElseThrow(()->ApiException.notFound("MEAL_NOT_FOUND","Refeição não encontrada."));}
 @Transactional(readOnly=true) public Page<MealSummary> listMeals(UUID u,int p,int s,Instant from,Instant to){page(p,s);if(from!=null&&to!=null&&!to.isAfter(from))throw ApiException.badRequest("INVALID_DATE_RANGE","O limite final precisa ser posterior ao inicial.");return meals.list(u,p,s,from,to);}
 @Transactional public void deleteMeal(UUID u,UUID id){if(!meals.delete(u,id))throw ApiException.notFound("MEAL_NOT_FOUND","Refeição não encontrada.");}
 @Transactional public Goal createGoal(UUID u,GoalRequest r){
  if(r.endsOn()!=null&&r.endsOn().isBefore(r.startsOn()))throw ApiException.badRequest("INVALID_GOAL_PERIOD","A data final da meta não pode anteceder a inicial.");
  if(r.caloriesKcal()==null&&r.proteinGrams()==null&&r.carbohydrateGrams()==null&&r.fatGrams()==null&&r.fiberGrams()==null)throw ApiException.badRequest("EMPTY_GOAL","Informe pelo menos um valor de meta.");
  try{UUID id=goals.create(u,r);return goals.current(u,r.startsOn()).filter(g->g.id().equals(id)).orElseThrow();}
  catch(IllegalStateException ex){throw ApiException.conflict("GOAL_PERIOD_OVERLAP",ex.getMessage());}
 }
 @Transactional(readOnly=true) public Goal currentGoal(UUID u,LocalDate date){
  String zone=foods.userTimeZone(u);LocalDate effective=date==null?LocalDate.now(ZoneId.of(zone)):date;
  return goals.current(u,effective).orElse(null);
 }
 @Transactional(readOnly=true) public DailySummary daily(UUID u,LocalDate date){
  String zone=foods.userTimeZone(u);ZoneId z=ZoneId.of(zone);LocalDate effective=date==null?LocalDate.now(z):date;
  Instant from=effective.atStartOfDay(z).toInstant(),to=effective.plusDays(1).atStartOfDay(z).toInstant();
  DailyTotals t=meals.totals(u,from,to);return new DailySummary(effective,zone,t.calories(),t.protein(),t.carbs(),t.fat(),t.fiber(),t.sodium(),currentGoal(u,effective));
 }
 private void page(int p,int s){if(p<0||s<1||s>100)throw ApiException.badRequest("INVALID_PAGE","Parâmetros de paginação inválidos.");}
}
