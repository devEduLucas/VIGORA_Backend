package com.fitness.fitness_api.identity.service;

import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class AuthRateLimitCleanup {
    private final AuthRateLimitService rateLimitService;

    @Scheduled(fixedDelayString = "${security.rate-limit.cleanup-delay-ms:3600000}")
    public void removeExpiredBuckets() {
        rateLimitService.cleanupExpiredBuckets();
    }
}
