package com.fitness.fitness_api.training.service;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.*;

class TrainingSessionRulesTest {
 @Test void hashesCanonicalPayloadDeterministically() {
  assertEquals(TrainingSessionRules.payloadHash("{\"id\":1}"),TrainingSessionRules.payloadHash("{\"id\":1}"));
  assertNotEquals(TrainingSessionRules.payloadHash("{\"id\":1}"),TrainingSessionRules.payloadHash("{\"id\":2}"));
 }
 @Test void estimatesMetCaloriesUsingSecondsAndKilograms() {
  assertEquals(new BigDecimal("252.00"),TrainingSessionRules.estimateCalories(new BigDecimal("6.0"),new BigDecimal("80.0"),1800));
 }
 @Test void returnsNoEstimateWithoutValidatedMetWeightOrDuration() {
  assertNull(TrainingSessionRules.estimateCalories(null,new BigDecimal("80"),1800));
  assertNull(TrainingSessionRules.estimateCalories(new BigDecimal("6"),null,1800));
  assertNull(TrainingSessionRules.estimateCalories(new BigDecimal("6"),new BigDecimal("80"),0));
 }
}
