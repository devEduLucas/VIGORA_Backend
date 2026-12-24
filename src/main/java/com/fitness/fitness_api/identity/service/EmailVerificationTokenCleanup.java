package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.repository.EmailVerificationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Component
@RequiredArgsConstructor
public class EmailVerificationTokenCleanup {

    private final EmailVerificationRepository repository;

    @Scheduled(fixedDelayString = "${security.rate-limit.cleanup-delay-ms:3600000}")
    public void removeExpiredAndOldConsumedTokens() {
        repository.deleteExpiredAndOldConsumed(LocalDateTime.now(ZoneOffset.UTC));
    }
}
