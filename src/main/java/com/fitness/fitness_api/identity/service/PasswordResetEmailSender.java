package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.security.PasswordResetProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class PasswordResetEmailSender {

    private final BrevoEmailClient brevoEmailClient;
    private final PasswordResetProperties properties;

    public PasswordResetEmailSender(
            BrevoEmailClient brevoEmailClient,
            PasswordResetProperties properties) {
        this.brevoEmailClient = brevoEmailClient;
        this.properties = properties;
    }

    public boolean isAvailable() {
        return brevoEmailClient.isAvailable() && properties.hasLinkConfiguration();
    }

    public void sendResetLink(String recipient, String rawToken) {
        if (!isAvailable()) {
            throw new EmailDeliveryException("Brevo password reset email delivery is not configured.");
        }

        String link = UriComponentsBuilder.fromUriString(properties.resetUrl())
            .queryParam("token", rawToken)
            .build()
            .encode()
            .toUriString();

        String message = """
            Recebemos uma solicitação para redefinir a senha da sua conta VIGORA.

            Use o link abaixo para escolher uma nova senha. Este link é válido por tempo limitado e pode ser usado uma única vez:

            %s

            Se você não solicitou esta alteração, ignore esta mensagem. Sua senha atual continuará válida.
            """.formatted(link);

        brevoEmailClient.send(
            properties.mailFrom(),
            recipient,
            "Redefinição de senha — VIGORA",
            message
        );
    }
}
