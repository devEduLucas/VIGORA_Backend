package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.security.PasswordResetProperties;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriComponentsBuilder;

@Component
public class PasswordResetEmailSender {

    private final ObjectProvider<JavaMailSender> mailSenderProvider;
    private final PasswordResetProperties properties;

    public PasswordResetEmailSender(
            ObjectProvider<JavaMailSender> mailSenderProvider,
            PasswordResetProperties properties) {
        this.mailSenderProvider = mailSenderProvider;
        this.properties = properties;
    }

    public boolean isAvailable() {
        return properties.hasDeliveryConfiguration() && mailSenderProvider.getIfAvailable() != null;
    }

    public void sendResetLink(String recipient, String rawToken) {
        JavaMailSender mailSender = mailSenderProvider.getIfAvailable();
        if (mailSender == null || !properties.hasDeliveryConfiguration()) {
            throw new IllegalStateException("Password reset e-mail delivery is not configured.");
        }

        String link = UriComponentsBuilder.fromUriString(properties.resetUrl())
            .queryParam("token", rawToken)
            .build()
            .encode()
            .toUriString();

        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(properties.mailFrom());
        message.setTo(recipient);
        message.setSubject("Redefinição de senha — VIGORA");
        message.setText("""
            Recebemos uma solicitação para redefinir a senha da sua conta VIGORA.

            Use o link abaixo para escolher uma nova senha. Este link é válido por tempo limitado e pode ser usado uma única vez:

            %s

            Se você não solicitou esta alteração, ignore esta mensagem. Sua senha atual continuará válida.
            """.formatted(link));

        mailSender.send(message);
    }
}
