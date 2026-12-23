package com.fitness.fitness_api.training.service;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class TrainingSessionRules {
 private TrainingSessionRules(){}
 public static String payloadHash(String canonicalPayload){
  try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(canonicalPayload.getBytes(StandardCharsets.UTF_8)));}
  catch(NoSuchAlgorithmException e){throw new IllegalStateException("SHA-256 is required by the Java platform.",e);}
 }
 public static BigDecimal estimateCalories(BigDecimal met,BigDecimal weightKg,long durationSeconds){
  if(met==null||weightKg==null||durationSeconds<=0)return null;
  return met.multiply(new BigDecimal("3.5")).multiply(weightKg)
   .multiply(BigDecimal.valueOf(durationSeconds)).divide(new BigDecimal("12000"),2,RoundingMode.HALF_UP);
 }
}
