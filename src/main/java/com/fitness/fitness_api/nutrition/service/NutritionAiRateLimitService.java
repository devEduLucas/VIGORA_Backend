package com.fitness.fitness_api.nutrition.service;

import com.fitness.fitness_api.nutrition.repository.NutritionAiRateLimitRepository;
import com.fitness.fitness_api.shared.api.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
public class NutritionAiRateLimitService {

    private static final Duration WINDOW = Duration.ofHours(1);
    private static final Duration RETENTION = Duration.ofDays(2);

    private final NutritionAiRateLimitRepository repository;
    private final int maximumAnalysesPerHour;

    public NutritionAiRateLimitService(
            NutritionAiRateLimitRepository repository,
            @Value("${nutrition.ai.rate-limit.max-analyses-per-user-per-hour:20}") int maximumAnalysesPerHour) {
        this.repository = repository;
        if (maximumAnalysesPerHour < 1 || maximumAnalysesPerHour > 10_000) {
            throw new IllegalArgumentException("Nutrition AI rate limit must be between 1 and 10,000.");
        }
        this.maximumAnalysesPerHour = maximumAnalysesPerHour;
    }

    @Transactional(noRollbackFor = ApiException.class)
    public void checkAllowed(UUID userId) {
        Instant now = Instant.now();
        long windowSeconds = WINDOW.toSeconds();
        long bucketSeconds = Math.floorDiv(now.getEpochSecond(), windowSeconds) * windowSeconds;
        Instant bucketStart = Instant.ofEpochSecond(bucketSeconds);

        int requests = repository.increment(userId, bucketStart);
        repository.deleteExpired(now.minus(RETENTION));

        if (requests > maximumAnalysesPerHour) {
            long retryAfter = bucketSeconds + windowSeconds - now.getEpochSecond();
            throw new ApiException(
                HttpStatus.TOO_MANY_REQUESTS,
                "NUTRITION_AI_RATE_LIMIT",
                "Você atingiu o limite de análises com IA por hora. Tente novamente em "
                    + Math.max(1, retryAfter) + " segundos."
            );
        }
    }
}
