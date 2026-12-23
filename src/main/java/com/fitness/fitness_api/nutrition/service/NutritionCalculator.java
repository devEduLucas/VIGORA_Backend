package com.fitness.fitness_api.nutrition.service;
import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import java.math.*;
import java.util.*;

public final class NutritionCalculator {
 private NutritionCalculator(){}
 public static Calculated calculate(FoodDetail food,FoodPortion portion,BigDecimal quantity,String unit){
  if(quantity==null||quantity.signum()<=0)throw new IllegalArgumentException("A quantidade consumida deve ser maior que zero.");
  BigDecimal grams=null,ml=null;String storedUnit=unit;
  if(portion!=null){
   BigDecimal factor=quantity.divide(portion.referenceQuantity(),10,RoundingMode.HALF_UP);
   grams=portion.equivalentGrams()==null?null:portion.equivalentGrams().multiply(factor);
   ml=portion.equivalentMl()==null?null:portion.equivalentMl().multiply(factor);
   storedUnit=portion.referenceUnit();
  }else if("G".equals(unit)){grams=quantity;}else if("ML".equals(unit)){ml=quantity;}
  else throw new IllegalArgumentException("Informe uma unidade G/ML ou selecione uma porção cadastrada para o alimento.");

  BigDecimal base;
  if("G".equals(food.baseMeasure())){
   if(grams==null){if(ml==null||food.densityGramsPerMl()==null)throw new IllegalArgumentException("Não é possível converter volume em gramas sem densidade validada para este alimento.");grams=ml.multiply(food.densityGramsPerMl());}
   base=grams;
  }else if("ML".equals(food.baseMeasure())){
   if(ml==null){if(grams==null||food.densityGramsPerMl()==null)throw new IllegalArgumentException("Não é possível converter massa em volume sem densidade validada para este alimento.");ml=grams.divide(food.densityGramsPerMl(),6,RoundingMode.HALF_UP);}
   base=ml;
  }else throw new IllegalArgumentException("Base nutricional do alimento inválida.");

  Map<String,BigDecimal> values=new HashMap<>();
  for(NutrientValue n:food.nutrients())values.put(n.code(),n.quantityPer100());
  BigDecimal factor=base.divide(new BigDecimal("100"),10,RoundingMode.HALF_UP);
  BigDecimal kcal=scaled(values.get("ENERGY_KCAL"),factor);
  BigDecimal protein=scaled(values.get("PROTEIN_G"),factor);
  BigDecimal carbs=scaled(values.get("CARBOHYDRATE_G"),factor);
  BigDecimal fat=scaled(values.get("TOTAL_FAT_G"),factor);
  BigDecimal fiber=scaled(values.get("FIBER_G"),factor);
  BigDecimal sodium=values.containsKey("SODIUM_MG")?scaled(values.get("SODIUM_MG"),factor):null;
  TreeMap<String,BigDecimal> extra=new TreeMap<>();
  values.forEach((code,value)->{if(!Set.of("ENERGY_KCAL","PROTEIN_G","CARBOHYDRATE_G","TOTAL_FAT_G","FIBER_G","SODIUM_MG").contains(code))extra.put(code,scaled(value,factor));});
  String json=extra.isEmpty()?null:toJson(extra);
  return new Calculated(round(grams),round(ml),kcal,protein,carbs,fat,fiber,sodium,json,storedUnit,base);
 }
 private static BigDecimal scaled(BigDecimal v,BigDecimal f){return v==null?BigDecimal.ZERO:v.multiply(f).setScale(3,RoundingMode.HALF_UP);}
 private static BigDecimal round(BigDecimal v){return v==null?null:v.setScale(3,RoundingMode.HALF_UP);}
 private static String toJson(Map<String,BigDecimal> values){StringJoiner j=new StringJoiner(",","{","}");values.forEach((k,v)->j.add("\""+k+"\":"+v.toPlainString()));return j.toString();}
 public record Calculated(BigDecimal grams,BigDecimal milliliters,BigDecimal calories,BigDecimal protein,BigDecimal carbs,
  BigDecimal fat,BigDecimal fiber,BigDecimal sodium,String otherNutrients,String unit,BigDecimal baseQuantity){}
}
