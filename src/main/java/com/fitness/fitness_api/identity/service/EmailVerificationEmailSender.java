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
            Sua conta VIGORA foi criada e precisa ser ativada.

            Confirme seu endereço de e-mail pelo link abaixo. Ele expira em breve e pode ser usado uma única vez:

            %s

            Se você não criou esta conta, ignore esta mensagem.
            """.formatted(link));

        mailSender.send(message);
    }
}
