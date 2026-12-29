package com.fitness.fitness_api.identity.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class EmailVerificationDtos {

    private EmailVerificationDtos() {
    }

    public record Request(
        @NotBlank(message = "O e-mail é obrigatório.")
        @Email(message = "Informe um e-mail válido.")
        @Size(max = 254, message = "O e-mail deve ter no máximo 254 caracteres.")
        String email
    ) {
    }

    public record Confirm(
        @NotBlank(message = "O token é obrigatório.")
        @Pattern(regexp = "^[A-Za-z0-9_-]{43}$", message = "O token de confirmação é inválido.")
        String token
    ) {
    }

    public record Accepted(String message) {
    }
}
