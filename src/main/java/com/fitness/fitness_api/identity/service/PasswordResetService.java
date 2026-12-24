package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.domain.Usuario;
import com.fitness.fitness_api.identity.domain.UsuarioStatus;
import com.fitness.fitness_api.identity.dto.PasswordResetDtos.ResetPasswordRequest;
import com.fitness.fitness_api.identity.repository.PasswordResetRepository;
import com.fitness.fitness_api.identity.repository.PasswordResetRepository.PasswordResetToken;
import com.fitness.fitness_api.identity.repository.UsuarioRepository;
import com.fitness.fitness_api.identity.security.PasswordResetProperties;
import com.fitness.fitness_api.shared.api.ApiException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.mail.MailException;
import org.springframework.security.crypto.password.PasswordEncoder;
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
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final PasswordResetRepository resetRepository;
    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetEmailSender emailSender;
    private final PasswordResetProperties properties;

    public PasswordResetService(
            PasswordResetRepository resetRepository,
            UsuarioRepository usuarioRepository,
            PasswordEncoder passwordEncoder,
            PasswordResetEmailSender emailSender,
            PasswordResetProperties properties) {
        this.resetRepository = resetRepository;
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailSender = emailSender;
        this.properties = properties;
    }

    @Transactional
    public void requestPasswordReset(String email) {
        // Fail closed before looking up the account, so missing SMTP configuration cannot
        // turn this endpoint into an account-enumeration oracle.
        if (!emailSender.isAvailable()) {
            throw ApiException.serviceUnavailable(
                "PASSWORD_RESET_UNAVAILABLE",
                "A recuperação de senha está temporariamente indisponível."
            );
        }

        Optional<Usuario> candidate = usuarioRepository.findByEmailIgnoreCase(normalizeEmail(email))
            .filter(Usuario::estaAutenticavel);
        if (candidate.isEmpty()) {
            return;
        }

        Usuario usuario = candidate.orElseThrow();
        String rawToken = generateToken();

        // The token is only persisted after the provider accepts the message. Failed delivery
        // leaves any previously issued link untouched and never logs the raw token or address.
        try {
            emailSender.sendResetLink(usuario.getEmail(), rawToken);
        } catch (MailException exception) {
            log.warn("Password reset e-mail delivery failed; no new reset token was persisted.");
            return;
        }

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        resetRepository.issueForUser(
            usuario.getId(),
            hash(rawToken),
            now.plus(properties.tokenTtl())
        );
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String rawPassword = request.newPassword();
        if (rawPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw ApiException.badRequest(
                "INVALID_PASSWORD",
                "A senha ultrapassa o limite seguro de tamanho suportado pelo algoritmo de hash."
            );
        }

        PasswordResetToken token = resetRepository.findByHashForUpdate(hash(request.token()))
            .orElseThrow(PasswordResetService::invalidToken);

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (token.usedAt() != null
                || !token.expiresAt().isAfter(now)
                || !UsuarioStatus.ATIVO.name().equals(token.userStatus())
                || token.emailVerifiedAt() == null) {
            throw invalidToken();
        }

        String encodedPassword = passwordEncoder.encode(rawPassword);
        if (!resetRepository.updatePasswordAndRevokeSessions(token.userId(), encodedPassword)) {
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
            throw new IllegalStateException("SHA-256 is required for password reset tokens.", exception);
        }
    }

    private static ApiException invalidToken() {
        return ApiException.badRequest(
            "INVALID_PASSWORD_RESET_TOKEN",
            "O token de recuperação é inválido, expirou ou já foi utilizado."
        );
    }
}
