package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.security.BrevoEmailProperties;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class BrevoEmailClient {

    private static final String TRANSACTIONAL_EMAIL_ENDPOINT =
        "https://api.brevo.com/v3/smtp/email";

    private final RestClient restClient;
    private final BrevoEmailProperties properties;

    @Autowired
    public BrevoEmailClient(BrevoEmailProperties properties) {
        this(RestClient.create(), properties);
    }

    BrevoEmailClient(RestClient restClient, BrevoEmailProperties properties) {
        this.restClient = restClient;
        this.properties = properties;
    }

    public boolean isAvailable() {
        return properties.isConfigured();
    }

    public void send(String senderEmail, String recipient, String subject, String textContent) {
        send(senderEmail, recipient, subject, textContent, null);
    }

    public void send(
            String senderEmail,
            String recipient,
            String subject,
            String textContent,
            String htmlContent) {
        if (!isAvailable()) {
            throw new EmailDeliveryException("Brevo transactional email API is not configured.");
        }

        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("sender", Map.of(
            "name", properties.senderName(),
            "email", senderEmail
        ));
        payload.put("to", List.of(Map.of("email", recipient)));
        payload.put("subject", subject);
        payload.put("textContent", textContent);
        if (htmlContent != null && !htmlContent.isBlank()) {
            payload.put("htmlContent", htmlContent);
        }

        try {
            restClient.post()
                .uri(TRANSACTIONAL_EMAIL_ENDPOINT)
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .header("api-key", properties.apiKey())
                .body(payload)
                .retrieve()
                .toBodilessEntity();
        } catch (RestClientException exception) {
            // Keep provider response details and credentials out of API responses.
            throw new EmailDeliveryException(
                "Brevo did not accept the transactional email request.",
                exception
            );
        }
    }
}
