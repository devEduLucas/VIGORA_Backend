package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.security.EmailVerificationProperties;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class EmailVerificationEmailSender {

    private final BrevoEmailClient brevoEmailClient;
    private final EmailVerificationProperties properties;

    public EmailVerificationEmailSender(
            BrevoEmailClient brevoEmailClient,
            EmailVerificationProperties properties) {
        this.brevoEmailClient = brevoEmailClient;
        this.properties = properties;
    }

    public boolean isAvailable() {
        return brevoEmailClient.isAvailable() && properties.hasLinkConfiguration();
    }

    public void sendVerificationLink(String recipient, String rawToken) {
        if (!isAvailable()) {
            throw new EmailDeliveryException("Brevo email verification delivery is not configured.");
        }

        String link = UriComponentsBuilder.fromUriString(properties.verificationUrl())
            .queryParam("token", rawToken)
            .build()
            .encode()
            .toUriString();

        String message = """
            Falta apenas confirmar seu endereço de e-mail para concluir essa etapa da sua conta VIGORA.

            Acesse o link abaixo. Por segurança, ele expira em pouco tempo e só pode ser utilizado uma única vez:

            %s

            Se você não criou uma conta no VIGORA, ignore esta mensagem.
            """.formatted(link);

        brevoEmailClient.send(
            properties.mailFrom(),
            recipient,
            "Confirme seu e-mail — VIGORA",
            message
        );
    }
}
