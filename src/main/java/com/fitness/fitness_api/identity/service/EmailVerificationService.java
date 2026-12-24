package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.domain.Usuario;
import com.fitness.fitness_api.identity.dto.EmailVerificationDtos.VerifyEmailRequest;
import com.fitness.fitness_api.identity.repository.EmailVerificationRepository;
import com.fitness.fitness_api.identity.repository.EmailVerificationRepository.VerificationRecipient;
import com.fitness.fitness_api.identity.security.EmailVerificationProperties;
import com.fitness.fitness_api.shared.api.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;

@Service
public class EmailVerificationService {

    private static final Logger log = LoggerFactory.getLogger(EmailVerificationService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final EmailVerificationRepository repository;
    private final EmailVerificationEmailSender emailSender;
    private final EmailVerificationProperties properties;

    public EmailVerificationService(
            EmailVerificationRepository repository,
            EmailVerificationEmailSender emailSender,
            EmailVerificationProperties properties) {
        this.repository = repository;
        this.emailSender = emailSender;
        this.properties = properties;
    }

    @Transactional
    public void sendForNewRegistration(Usuario user) {
        ensureDeliveryAvailable();
        String rawToken = generateToken();

        try {
            emailSender.sendVerificationLink(user.getEmail(), rawToken);
        } catch (MailException exception) {
            log.warn("Email verification delivery failed during registration; account creation was rolled back.");
            throw unavailable();
        }

        if (!repository.issueForUser(
                user.getId(), hash(rawToken), LocalDateTime.now(ZoneOffset.UTC).plus(properties.tokenTtl()))) {
            throw unavailable();
        }
    }

    @Transactional
    public void requestVerification(String email) {
        ensureDeliveryAvailable();
        Optional<VerificationRecipient> recipient =
            repository.findPendingRecipient(normalizeEmail(email));
        if (recipient.isEmpty()) {
            return;
        }

        VerificationRecipient pending = recipient.orElseThrow();
        String rawToken = generateToken();
        try {
            emailSender.sendVerificationLink(pending.email(), rawToken);
        } catch (MailException exception) {
            log.warn("Email verification resend failed; the previous verification link remains valid.");
            return;
        }

        repository.issueForUser(
            pending.userId(), hash(rawToken), LocalDateTime.now(ZoneOffset.UTC).plus(properties.tokenTtl()));
    }

    @Transactional
    public void verifyEmail(VerifyEmailRequest request) {
        if (!repository.consumeAndActivate(hash(request.token()), LocalDateTime.now(ZoneOffset.UTC))) {
            throw ApiException.badRequest(
                "INVALID_EMAIL_VERIFICATION_TOKEN",
                "O link de verificação é inválido, expirou ou já foi utilizado."
            );
        }
    }

    private void ensureDeliveryAvailable() {
        if (!emailSender.isAvailable()) {
            throw unavailable();
        }
    }

    private static ApiException unavailable() {
        return ApiException.serviceUnavailable(
            "EMAIL_VERIFICATION_UNAVAILABLE",
            "A verificação de e-mail está temporariamente indisponível."
        );
    }

    private static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static String generateToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String hash(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception exception) {
            throw new IllegalStateException("SHA-256 is required for email verification tokens.", exception);
        }
    }
}
