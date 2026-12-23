package com.fitness.fitness_api.identity.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class EmailVerificationDtos {
    private EmailVerificationDtos() {
    }

    public record RequestVerificationRequest(
        @NotBlank
        @Email
        @Size(max = 254)
        String email
    ) {
    }

    public record VerifyEmailRequest(
        @NotBlank
        @Pattern(regexp = "[A-Za-z0-9_-]{43}")
        String token
    ) {
    }

    public record VerificationAccepted(String message) {
    }
}
