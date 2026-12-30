package com.fitness.fitness_api.identity.dto;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
public final class ProfileDtos {
 private ProfileDtos(){}
 public record ProfileUpdateRequest(LocalDate dateOfBirth,@DecimalMin("50.0") @DecimalMax("300.0") BigDecimal heightCm,
  @Pattern(regexp="SEDENTARIO|LEVE|MODERADO|ALTO|MUITO_ALTO") String activityLevel,@NotBlank @Size(max=64) String timeZone){}
 public record ProfileResponse(UUID userId,String fullName,String email,LocalDate dateOfBirth,BigDecimal heightCm,
  String activityLevel,String timeZone,BigDecimal latestWeightKg,BigDecimal bodyMassIndex){}
 public record MeasureRequest(@NotNull Instant measuredAt,@DecimalMin("0.01") @DecimalMax("500.0") BigDecimal weightKg,
  @DecimalMin("0.0") @DecimalMax("100.0") BigDecimal bodyFatPercent,@DecimalMin("0.0") BigDecimal waistCm,
  @DecimalMin("0.0") BigDecimal hipCm,@DecimalMin("0.0") BigDecimal armCm,@DecimalMin("0.0") BigDecimal thighCm,
  @Size(max=500) String notes){}
 public record Measure(UUID id,Instant measuredAt,BigDecimal weightKg,BigDecimal bodyFatPercent,BigDecimal waistCm,
  BigDecimal hipCm,BigDecimal armCm,BigDecimal thighCm,String notes){}
 public record ObjectiveRequest(@NotBlank @Pattern(regexp="TREINAMENTO|NUTRICAO|GERAL") String category,
  @NotBlank @Size(max=40) String type,@Size(max=500) String description,@NotNull LocalDate startsOn,LocalDate endsOn){}
 public record Objective(UUID id,String category,String type,String description,LocalDate startsOn,LocalDate endsOn,String status){}
 public record ObjectiveStatusRequest(@NotBlank @Pattern(regexp="ATIVO|CONCLUIDO|CANCELADO") String status){}
 public record RestrictionRequest(@NotBlank @Pattern(regexp="ALERGIA|INTOLERANCIA|RESTRICAO|PREFERENCIA") String type,
  @NotBlank @Size(max=180) String description,@Size(max=500) String notes){}
 public record Restriction(UUID id,String type,String description,String notes,Instant declaredAt){}
 public record ConsentRequest(@NotBlank @Size(max=60) String type,@NotBlank @Size(max=40) String termsVersion,
  @NotBlank @Size(max=255) String purpose,@NotNull Boolean accepted,@Size(max=40) String source){}
 public record Consent(UUID id,String type,String termsVersion,String purpose,boolean accepted,Instant acceptedAt,Instant revokedAt,String source){}
 public record DeleteAccountRequest(@Size(max=72) String password,@Size(max=8192) String googleIdToken){\n  public DeleteAccountRequest(String password){this(password,null);}\n }
}
