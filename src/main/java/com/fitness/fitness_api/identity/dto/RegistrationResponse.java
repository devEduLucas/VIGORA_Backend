package com.fitness.fitness_api.identity.dto;

public record RegistrationResponse(
    boolean emailVerificationRequired,
    String message
) {
}
