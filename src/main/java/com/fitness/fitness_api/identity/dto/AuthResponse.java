package com.fitness.fitness_api.identity.dto;

public record AuthResponse(
    String accessToken,
    String tokenType,
    long expiresIn,
    String refreshToken,
    UserResponse usuario
) {
}
