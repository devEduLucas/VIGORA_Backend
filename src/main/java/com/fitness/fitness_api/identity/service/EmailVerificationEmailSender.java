package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.security.EmailVerificationProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class EmailVerificationEmailSender {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final EmailVerificationProperties properties;

    public EmailVerificationEmailSender(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            EmailVerificationProperties properties) {
        this.mailSenderProvider = mailSenderProvider;
        this.properties = properties;
    }

    public boolean isAvailable() {
        return properties.hasDeliveryConfiguration() && mailSenderProvider.getIfAvailable() != null;
    }

    public void sendVerificationLink(String recipient, String rawToken) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null || !properties.hasDeliveryConfiguration()) {
            throw new IllegalStateException("Email verification delivery is not configured.");
        }

        String link = UriComponentsBuilder.fromUriString(properties.verificationUrl())
            .queryParam("token", rawToken)
            .build()
            .encode()
            .toUriString();

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.mailFrom());
        message.setTo(recipient);
        message.setSubject("Confirme seu e-mail — VIGORA");
        message.setText("""
            Falta apenas confirmar seu endereço de e-mail para concluir essa etapa da sua conta VIGORA.

            Acesse o link abaixo. Por segurança, ele expira em pouco tempo e só pode ser utilizado uma vez:

            %s

            Se você não criou uma conta no VIGORA, ignore esta mensagem.
            """.formatted(link));

        mailSender.send(message);
    }
}
