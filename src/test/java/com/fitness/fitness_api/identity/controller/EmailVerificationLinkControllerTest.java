package com.fitness.fitness_api.identity.controller;

import com.fitness.fitness_api.identity.service.EmailVerificationService;
import com.fitness.fitness_api.shared.api.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class EmailVerificationLinkControllerTest {

    @Mock
    private EmailVerificationService emailVerificationService;

    private EmailVerificationLinkController controller;

    @BeforeEach
    void setUp() {
        controller = new EmailVerificationLinkController(emailVerificationService);
    }

    @Test
    void getShowsBrandedConfirmationFormWithoutConsumingToken() {
        ResponseEntity<String> response = controller.showConfirmation("one-time-token");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(MediaType.TEXT_HTML, response.getHeaders().getContentType());
        assertTrue(response.getBody().contains("Confirmar meu e-mail"));
        assertTrue(response.getBody().contains("name=\"token\" value=\"one-time-token\""));
        assertTrue(response.getBody().contains("VIGORA"));
        verify(emailVerificationService, never()).confirmEmail(anyString());
    }

    @Test
    void postConfirmsTokenAndOffersReturnToTheMobileApp() {
        ResponseEntity<String> response = controller.confirm("one-time-token");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertTrue(response.getBody().contains("Seu e-mail está confirmado!"));
        assertTrue(response.getBody().contains("vigora://verify-email?verified=true"));
        verify(emailVerificationService).confirmEmail("one-time-token");
    }

    @Test
    void invalidTokenProducesBrandedHtmlError() {
        doThrow(ApiException.badRequest(
            "INVALID_EMAIL_VERIFICATION_TOKEN",
            "O link de confirmação é inválido, expirou ou já foi utilizado."
        )).when(emailVerificationService).confirmEmail("expired-token");

        ResponseEntity<String> response = controller.confirm("expired-token");

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().contains("Não foi possível confirmar"));
        assertTrue(response.getBody().contains("O link de confirmação é inválido"));
    }

    @Test
    void missingTokenDoesNotRenderAConfirmationForm() {
        ResponseEntity<String> response = controller.showConfirmation(" ");

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertTrue(response.getBody().contains("Link incompleto"));
        verifyNoInteractions(emailVerificationService);
    }
}
