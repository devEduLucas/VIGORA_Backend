package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.domain.Papel;
import com.fitness.fitness_api.identity.domain.Usuario;
import com.fitness.fitness_api.identity.domain.UsuarioStatus;
import com.fitness.fitness_api.identity.dto.AuthResponse;
import com.fitness.fitness_api.identity.dto.GoogleAuthDtos.GoogleRegisterRequest;
import com.fitness.fitness_api.identity.dto.ProfileDtos.ConsentRequest;
import com.fitness.fitness_api.identity.dto.UserResponse;
import com.fitness.fitness_api.identity.exception.IdentityExceptions.EmailAlreadyRegisteredException;
import com.fitness.fitness_api.identity.repository.PapelRepository;
import com.fitness.fitness_api.identity.repository.ProfileRepository;
import com.fitness.fitness_api.identity.repository.UsuarioRepository;
import com.fitness.fitness_api.shared.api.ApiException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Locale;

@Service
public class GoogleAuthService {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String TERMS_VERSION = "DRAFT-0.1";
    private static final String CONSENT_PURPOSE =
        "Aceite dos Termos de Uso e ciência da Política de Privacidade do VIGORA.";

    private final GoogleIdTokenVerifier tokenVerifier;
    private final UsuarioRepository usuarioRepository;
    private final PapelRepository papelRepository;
    private final ProfileRepository profileRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenService jwtTokenService;
    private final RefreshTokenService refreshTokenService;

    public GoogleAuthService(
            GoogleIdTokenVerifier tokenVerifier,
            UsuarioRepository usuarioRepository,
            PapelRepository papelRepository,
            ProfileRepository profileRepository,
            PasswordEncoder passwordEncoder,
            JwtTokenService jwtTokenService,
            RefreshTokenService refreshTokenService) {
        this.tokenVerifier = tokenVerifier;
        this.usuarioRepository = usuarioRepository;
        this.papelRepository = papelRepository;
        this.profileRepository = profileRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtTokenService = jwtTokenService;
        this.refreshTokenService = refreshTokenService;
    }

    @Transactional
    public AuthResponse login(String idToken) {
        GoogleIdTokenVerifier.VerifiedGoogleIdentity identity = tokenVerifier.verify(idToken);
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(identity.email())
            .filter(Usuario::estaAtivo)
            .orElseThrow(() -> new ApiException(
                HttpStatus.NOT_FOUND,
                "GOOGLE_ACCOUNT_NOT_REGISTERED",
                "Não encontramos uma conta VIGORA com esse e-mail. Crie sua conta para continuar."
            ));

        // A signed Google ID token with email_verified=true is a trusted proof of
        // ownership of the same e-mail address. It can complete a pending e-mail check.
        if (usuario.getEmailVerificadoEm() == null) {
            usuario.setEmailVerificadoEm(LocalDateTime.now(ZoneOffset.UTC));
            usuarioRepository.saveAndFlush(usuario);
        }

        return createAuthResponse(usuario);
    }

    @Transactional
    public AuthResponse register(GoogleRegisterRequest request) {
        if (!request.acceptedTerms()) {
            throw ApiException.badRequest(
                "LEGAL_ACCEPTANCE_REQUIRED",
                "É necessário aceitar os Termos de Uso e a Política de Privacidade para criar uma conta."
            );
        }

        GoogleIdTokenVerifier.VerifiedGoogleIdentity identity = tokenVerifier.verify(request.idToken());
        if (usuarioRepository.existsByEmailIgnoreCase(identity.email())) {
            throw new EmailAlreadyRegisteredException();
        }

        Papel defaultRole = papelRepository.findByCodigo("USER")
            .orElseThrow(() -> new IllegalStateException("The USER role is missing from the database."));

        Usuario usuario = new Usuario();
        usuario.setNomeCompleto(resolveDisplayName(identity.name(), identity.email()));
        usuario.setEmail(identity.email());
        // Google owns the credential. Store a high-entropy, unknown password hash so
        // the account continues to use the same non-null schema as password accounts.
        usuario.setSenhaHash(passwordEncoder.encode(generateUnusablePassword()));
        usuario.setStatus(UsuarioStatus.ATIVO);
        usuario.setEmailVerificadoEm(LocalDateTime.now(ZoneOffset.UTC));
        usuario.adicionarPapel(defaultRole);

        try {
            usuarioRepository.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException exception) {
            throw new EmailAlreadyRegisteredException();
        }

        profileRepository.recordConsent(
            usuario.getId(),
            new ConsentRequest(
                "ACEITE_TERMOS_E_PRIVACIDADE",
                TERMS_VERSION,
                CONSENT_PURPOSE,
                true,
                "APP_MOBILE"
            )
        );

        Usuario persisted = usuarioRepository.findByEmailIgnoreCase(identity.email())
            .orElseThrow(() -> new IllegalStateException("The Google account could not be reloaded."));
        return createAuthResponse(persisted);
    }

    private AuthResponse createAuthResponse(Usuario usuario) {
        return new AuthResponse(
            jwtTokenService.generateAccessToken(usuario),
            "Bearer",
            jwtTokenService.accessTokenExpiresInSeconds(),
            refreshTokenService.issue(usuario),
            UserResponse.from(usuario)
        );
    }

    private static String resolveDisplayName(String name, String email) {
        String candidate = name == null || name.isBlank()
            ? email.substring(0, email.indexOf('@'))
            : name.trim();
        return candidate.length() <= 160 ? candidate : candidate.substring(0, 160);
    }

    private static String generateUnusablePassword() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
