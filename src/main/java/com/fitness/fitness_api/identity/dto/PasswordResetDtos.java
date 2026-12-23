package com.fitness.fitness_api.identity.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public final class PasswordResetDtos {

    private PasswordResetDtos() {
    }

    public record ForgotPasswordRequest(
        @NotBlank(message = "O e-mail é obrigatório.")
        @Email(message = "Informe um e-mail válido.")
        @Size(max = 254, message = "O e-mail deve ter no máximo 254 caracteres.")
        String email
    ) {
    }

    public record ResetPasswordRequest(
        @NotBlank(message = "O token é obrigatório.")
        @Pattern(regexp = "^[A-Za-z0-9_-]{43}$", message = "O token de recuperação é inválido.")
        String token,

        @NotBlank(message = "A nova senha é obrigatória.")
        @Size(min = 12, max = 72, message = "A senha deve ter entre 12 e 72 caracteres.")
        String newPassword
    ) {
    }

    public record PasswordResetAccepted(String message) {
    }
}
