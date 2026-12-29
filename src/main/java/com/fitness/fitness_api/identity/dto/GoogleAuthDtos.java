package com.fitness.fitness_api.identity.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public final class GoogleAuthDtos {

    private GoogleAuthDtos() {
    }

    public record GoogleLoginRequest(
        @NotBlank(message = "O ID Token do Google é obrigatório.")
        @Size(max = 8192, message = "O ID Token do Google é inválido.")
        String idToken
    ) {
    }

    public record GoogleRegisterRequest(
        @NotBlank(message = "O ID Token do Google é obrigatório.")
        @Size(max = 8192, message = "O ID Token do Google é inválido.")
        String idToken,

        @AssertTrue(message = "É necessário aceitar os Termos de Uso e a Política de Privacidade.")
        boolean acceptedTerms
    ) {
    }
}
