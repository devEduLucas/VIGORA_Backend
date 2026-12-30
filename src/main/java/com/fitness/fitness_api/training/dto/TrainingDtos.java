package com.fitness.fitness_api.training.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class TrainingDtos {
    private TrainingDtos() {}

    public record Page<T>(List<T> content, int page, int size, long totalElements, int totalPages) {}

    public record MuscleInput(@NotNull UUID muscleGroupId, @NotBlank @Pattern(regexp = "PRIMARIO|SECUNDARIO|ESTABILIZADOR") String role,
                              @Min(1) @Max(255) int priority, @Min(1) @Max(5) Integer activationLevel) {}

    public record ExerciseSummary(UUID id, String name, String slug, String description, String category,
                                  String difficulty, boolean custom, long variationCount) {}
    public record ExerciseDetail(UUID id, String name, String slug, String description, String category,
                                 String difficulty, boolean custom, List<VariationSummary> variations) {}
    public record VariationSummary(UUID id, UUID exerciseId, String name, String slug, String description,
                                   String instructions, String difficulty, UUID mainEquipmentId, String mainEquipment,
                                   BigDecimal met, boolean custom, String muscleGroups, String accessoryEquipment,
                                   List<MediaSummary> media) {}
    public record MediaSummary(UUID id, String type, String storageProvider, String fileKey, String previewKey,
                               String format, String mimeType, BigDecimal durationSeconds, boolean primary, String status) {}
    public record ReferenceItem(UUID id, String code, String name, String category, String description) {}

    public record CreateExerciseRequest(@NotBlank @Size(max = 160) String name,
                                        @NotBlank @Size(max = 180) @Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*") String slug,
                                        @Size(max = 4000) String description,
                                        @NotBlank @Pattern(regexp = "FORCA|CARDIO|MOBILIDADE|ALONGAMENTO|FUNCIONAL|OUTRO") String category,
                                        @Pattern(regexp = "INICIANTE|INTERMEDIARIO|AVANCADO") String difficulty) {}

    public record UpdateExerciseRequest(@NotBlank @Size(max = 160) String name,
                                        @NotBlank @Size(max = 180) @Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*") String slug,
                                        @Size(max = 4000) String description,
                                        @NotBlank @Pattern(regexp = "FORCA|CARDIO|MOBILIDADE|ALONGAMENTO|FUNCIONAL|OUTRO") String category,
                                        @Pattern(regexp = "INICIANTE|INTERMEDIARIO|AVANCADO") String difficulty) {}

    public record CreateVariationRequest(@NotBlank @Size(max = 160) String name,
                                         @NotBlank @Size(max = 180) @Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*") String slug,
                                         @Size(max = 4000) String description,
                                         @Size(max = 8000) String instructions,
                                         @Pattern(regexp = "INICIANTE|INTERMEDIARIO|AVANCADO") String difficulty,
                                         @NotNull UUID mainEquipmentId,
                                         @Size(max = 12) List<@NotNull @Valid MuscleInput> muscles,
                                         @Size(max = 12) List<@NotNull UUID> accessoryEquipmentIds) {}

    public record UpdateVariationRequest(@NotBlank @Size(max = 160) String name,
                                         @NotBlank @Size(max = 180) @Pattern(regexp = "[a-z0-9]+(?:-[a-z0-9]+)*") String slug,
                                         @Size(max = 4000) String description,
                                         @Size(max = 8000) String instructions,
                                         @Pattern(regexp = "INICIANTE|INTERMEDIARIO|AVANCADO") String difficulty,
                                         @NotNull UUID mainEquipmentId,
                                         @Size(max = 12) List<@NotNull @Valid MuscleInput> muscles,
                                         @Size(max = 12) List<@NotNull UUID> accessoryEquipmentIds) {}

    public record CreateWorkoutRequest(@NotBlank @Size(max = 140) String name, @Size(max = 600) String description) {}
    public record UpdateWorkoutRequest(@NotBlank @Size(max = 140) String name, @Size(max = 600) String description,
                                       @NotNull Boolean active) {}
    public record CreateDayRequest(@NotBlank @Size(max = 100) String name, @Size(max = 500) String notes) {}
    public record UpdateDayRequest(@NotBlank @Size(max = 100) String name, @Size(max = 500) String notes) {}
    public record ReorderItemsRequest(@NotEmpty @Size(max = 100) List<@NotNull UUID> orderedIds) {}


    public record PrescriptionInput(@Min(1) @Max(1000) int order, @Min(0) @Max(1000) Integer repsMin,
                                    @Min(0) @Max(1000) Integer repsMax, @DecimalMin("0.0") @Digits(integer = 5, fraction = 2) BigDecimal targetLoadKg,
                                    @Min(0) @Max(7200) Integer restSeconds, @Min(0) @Max(86400) Integer durationSeconds,
                                    @DecimalMin("0.0") @Digits(integer = 8, fraction = 2) BigDecimal distanceMeters,
                                    @DecimalMin("0.0") @DecimalMax("10.0") BigDecimal targetRpe, @Size(max = 300) String notes) {}
    public record AddWorkoutExerciseRequest(@NotNull UUID variationId, @Min(0) @Max(7200) Integer defaultRestSeconds,
                                            @Size(max = 500) String notes, @NotEmpty @Size(max = 100) List<@NotNull @Valid PrescriptionInput> prescriptions) {}
    public record UpdateWorkoutExerciseRequest(@NotNull UUID variationId, @Min(0) @Max(7200) Integer defaultRestSeconds,
                                               @Size(max = 500) String notes, @NotEmpty @Size(max = 100) List<@NotNull @Valid PrescriptionInput> prescriptions) {}

    public record WorkoutSummary(UUID id, String name, String description, boolean active, int version,
                                 Instant createdAt, Instant updatedAt) {}
    public record WorkoutDay(UUID id, String name, int order, String notes, List<WorkoutExercise> exercises) {}
    public record WorkoutExercise(UUID id, UUID variationId, String exerciseName, String variationName, int order,
                                  Integer defaultRestSeconds, String notes, List<PrescriptionInput> prescriptions) {}
    public record WorkoutDetail(UUID id, String name, String description, boolean active, int version,
                                List<WorkoutDay> days, Instant createdAt, Instant updatedAt) {}

    public record SessionSetInput(@NotNull UUID id, @Min(1) @Max(1000) int order,
                                  @NotBlank @Pattern(regexp = "NORMAL|AQUECIMENTO|DROP_SET|REST_PAUSE|FALHA|OUTRA") String type,
                                  @Min(0) @Max(1000) Integer reps, @DecimalMin("0.0") @Digits(integer = 5, fraction = 2) BigDecimal loadKg,
                                  @Min(0) @Max(7200) Integer restSeconds, @Min(0) @Max(86400) Integer durationSeconds,
                                  @DecimalMin("0.0") @Digits(integer = 8, fraction = 2) BigDecimal distanceMeters,
                                  @DecimalMin("0.0") @DecimalMax("10.0") BigDecimal rpe,
                                  @DecimalMin("0.0") @DecimalMax("10.0") BigDecimal rir, Instant completedAt,
                                  @Size(max = 300) String notes) {}

    public record SessionExerciseInput(@NotNull UUID id, UUID workoutExerciseId, @NotNull UUID variationId,
                                       @Min(1) @Max(1000) int order, Instant startedAt, Instant finishedAt,
                                       @Size(max = 800) String notes,
                                       @NotNull @Size(max = 100) List<@NotNull @Valid SessionSetInput> sets) {}

    public record SessionSyncRequest(@NotNull UUID id, UUID workoutId, UUID workoutDayId,
                                     @NotBlank @Size(max = 64) String timeZone, @NotNull Instant startedAt,
                                     @Size(max = 1000) String notes,
                                     @NotEmpty @Size(max = 50) List<@NotNull @Valid SessionExerciseInput> exercises) {}

    public record CompleteSessionRequest(@NotNull Instant finishedAt,
                                         @DecimalMin("0.0") @DecimalMax("10.0") BigDecimal perceivedEffort,
                                         @Size(max = 1000) String notes) {}

    public record SessionSet(UUID id, int order, String type, Integer reps, BigDecimal loadKg, Integer restSeconds,
                             Integer durationSeconds, BigDecimal distanceMeters, BigDecimal rpe, BigDecimal rir,
                             Instant completedAt, String notes) {}
    public record SessionExercise(UUID id, UUID variationId, int order, String exerciseNameSnapshot,
                                  String variationNameSnapshot, String equipmentSnapshot, BigDecimal metSnapshot,
                                  String muscleGroupsSnapshot, Instant startedAt, Instant finishedAt, String notes,
                                  List<PrescriptionInput> prescriptions, List<SessionSet> sets) {}
    public record SessionSummary(UUID id, String status, Instant startedAt, Instant finishedAt, String workoutName,
                                 String dayName, BigDecimal weightKgSnapshot, BigDecimal estimatedCalories) {}
    public record SessionDetail(UUID id, String status, Instant startedAt, Instant finishedAt, String timeZone,
                                String notes, BigDecimal perceivedEffort, String workoutName, String dayName,
                                BigDecimal weightKgSnapshot, BigDecimal estimatedCalories,
                                List<SessionExercise> exercises) {}
}
