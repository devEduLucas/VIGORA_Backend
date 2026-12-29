package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.security.BrevoEmailProperties;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;

class BrevoEmailClientTest {

    private static final String API_KEY = "test-brevo-api-key";
    private static final String ENDPOINT = "https://api.brevo.com/v3/smtp/email";

    @Test
    void sendsTransactionalEmailThroughBrevoHttpsApi() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        BrevoEmailClient client = new BrevoEmailClient(
            builder.build(),
            new BrevoEmailProperties(API_KEY, "VIGORA")
        );

        server.expect(requestTo(ENDPOINT))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header("api-key", API_KEY))
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
            .andExpect(content().json("""
                {
                  "sender": {
                    "name": "VIGORA",
                    "email": "no-reply@vigora.example"
                  },
                  "to": [
                    { "email": "person@example.com" }
                  ],
                  "subject": "Confirme seu e-mail",
                  "textContent": "Use this link"
                }
                """, true))
            .andRespond(withStatus(HttpStatus.CREATED)
                .contentType(MediaType.APPLICATION_JSON)
                .body("{\"messageId\":\"test-message-id\"}"));

        client.send(
            "no-reply@vigora.example",
            "person@example.com",
            "Confirme seu e-mail",
            "Use this link"
        );

        server.verify();
    }

    @Test
    void reportsProviderRejectionAsDeliveryFailure() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        BrevoEmailClient client = new BrevoEmailClient(
            builder.build(),
            new BrevoEmailProperties(API_KEY, "VIGORA")
        );

        server.expect(requestTo(ENDPOINT))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThrows(EmailDeliveryException.class, () -> client.send(
            "no-reply@vigora.example",
            "person@example.com",
            "Reset password",
            "Use this link"
        ));

        server.verify();
    }

    @Test
    void reportsUnavailableWhenApiKeyIsMissingWithoutMakingARequest() {
        BrevoEmailClient client = new BrevoEmailClient(
            RestClient.builder(),
            new BrevoEmailProperties("", "VIGORA")
        );

        assertFalse(client.isAvailable());
        assertThrows(EmailDeliveryException.class, () -> client.send(
            "no-reply@vigora.example",
            "person@example.com",
            "Reset password",
            "Use this link"
        ));
    }
}
