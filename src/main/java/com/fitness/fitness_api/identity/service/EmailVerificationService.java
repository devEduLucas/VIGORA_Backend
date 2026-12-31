package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.domain.Usuario;
import com.fitness.fitness_api.identity.domain.UsuarioStatus;
import com.fitness.fitness_api.identity.repository.EmailVerificationRepository;
import com.fitness.fitness_api.identity.repository.EmailVerificationRepository.EmailVerificationToken;
import com.fitness.fitness_api.identity.repository.UsuarioRepository;
import com.fitness.fitness_api.identity.security.EmailVerificationProperties;
import com.fitness.fitness_api.shared.api.ApiException;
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

    private static final SecureRandom RANDOM = new SecureRandom();

    private final EmailVerificationRepository verificationRepository;
    private final UsuarioRepository usuarioRepository;
    private final EmailVerificationEmailSender emailSender;
    private final EmailVerificationProperties properties;

    public EmailVerificationService(
            EmailVerificationRepository verificationRepository,
            UsuarioRepository usuarioRepository,
            EmailVerificationEmailSender emailSender,
            EmailVerificationProperties properties) {
        this.verificationRepository = verificationRepository;
        this.usuarioRepository = usuarioRepository;
        this.emailSender = emailSender;
        this.properties = properties;
    }

    @Transactional
    public void requestVerification(String email) {
        // Validate Brevo delivery configuration before looking up an account to keep the
        // response independent of whether the address belongs to a registered user.
        if (!emailSender.isAvailable()) {
            throw ApiException.serviceUnavailable(
                "EMAIL_VERIFICATION_UNAVAILABLE",
                "A confirmação de e-mail está temporariamente indisponível."
            );
        }

        Optional<Usuario> candidate = usuarioRepository.findByEmailIgnoreCase(normalizeEmail(email))
            .filter(Usuario::estaAtivo)
            .filter(usuario -> usuario.getEmailVerificadoEm() == null);

        if (candidate.isEmpty()) {
            return;
        }

        Usuario usuario = candidate.orElseThrow();
        String rawToken = generateToken();

        try {
            emailSender.sendVerificationLink(
                usuario.getEmail(),
                usuario.getNomeCompleto(),
                rawToken
            );
        } catch (EmailDeliveryException exception) {
            throw ApiException.serviceUnavailable(
                "EMAIL_VERIFICATION_UNAVAILABLE",
                "Não foi possível enviar o e-mail de confirmação. Tente novamente."
            );
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        verificationRepository.issueForUser(
            usuario.getId(),
            hash(rawToken),
            now.plus(properties.tokenTtl())
        );
    }

    @Transactional
    public void confirmEmail(String rawToken) {
        EmailVerificationToken token = verificationRepository.findByHashForUpdate(hash(rawToken))
            .orElseThrow(EmailVerificationService::invalidToken);

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (token.usedAt() != null
                || token.emailVerifiedAt() != null
                || !token.expiresAt().isAfter(now)
                || !UsuarioStatus.ATIVO.name().equals(token.userStatus())) {
            throw invalidToken();
        }

        if (!verificationRepository.markEmailVerified(token.id(), token.userId())) {
            throw invalidToken();
        }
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
            throw new IllegalStateException("SHA-256 is required for e-mail verification tokens.", exception);
        }
    }

    private static ApiException invalidToken() {
        return ApiException.badRequest(
            "INVALID_EMAIL_VERIFICATION_TOKEN",
            "O link de confirmação é inválido, expirou ou já foi utilizado."
        );
    }
}
