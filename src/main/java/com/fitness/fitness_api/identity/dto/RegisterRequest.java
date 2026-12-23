package com.fitness.fitness_api.identity.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
    @NotBlank(message = "O nome completo é obrigatório.")
    @Size(max = 160, message = "O nome completo deve ter no máximo 160 caracteres.")
    String nomeCompleto,

    @NotBlank(message = "O e-mail é obrigatório.")
    @Email(message = "Informe um e-mail válido.")
    @Size(max = 254, message = "O e-mail deve ter no máximo 254 caracteres.")
    String email,

    @NotBlank(message = "A senha é obrigatória.")
    @Size(min = 12, max = 72, message = "A senha deve ter entre 12 e 72 caracteres.")
    String senha
) {
}
