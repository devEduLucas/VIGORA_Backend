package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.domain.Papel;
import com.fitness.fitness_api.identity.domain.Usuario;
import com.fitness.fitness_api.identity.domain.UsuarioStatus;
import com.fitness.fitness_api.identity.dto.AuthResponse;
import com.fitness.fitness_api.identity.dto.LoginRequest;
import com.fitness.fitness_api.identity.dto.RefreshRequest;
import com.fitness.fitness_api.identity.dto.RegisterRequest;
import com.fitness.fitness_api.identity.dto.UserResponse;
import com.fitness.fitness_api.identity.exception.IdentityExceptions.EmailAlreadyRegisteredException;
import com.fitness.fitness_api.identity.exception.IdentityExceptions.InvalidCredentialsException;
import com.fitness.fitness_api.identity.exception.IdentityExceptions.InvalidPasswordException;
import com.fitness.fitness_api.identity.repository.PapelRepository;
import com.fitness.fitness_api.identity.repository.UsuarioRepository;
import com.fitness.fitness_api.shared.api.ApiException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PapelRepository papelRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtTokenService jwtTokenService;
    private final RefreshTokenService refreshTokenService;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.email());
        String password = request.senha();

        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidPasswordException();
        }
        if (usuarioRepository.existsByEmailIgnoreCase(email)) {
            rejectDuplicateEmail(email);
        }

        Papel defaultRole = papelRepository.findByCodigo("USER")
            .orElseThrow(() -> new IllegalStateException("The USER role is missing from the database."));

        Usuario usuario = new Usuario();
        usuario.setNomeCompleto(request.nomeCompleto().trim());
        usuario.setEmail(email);
        usuario.setSenhaHash(passwordEncoder.encode(password));
        usuario.setStatus(UsuarioStatus.ATIVO);
        usuario.adicionarPapel(defaultRole);

        try {
            usuarioRepository.saveAndFlush(usuario);
        } catch (DataIntegrityViolationException exception) {
            throw new EmailAlreadyRegisteredException();
        }

        Usuario persisted = usuarioRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new IllegalStateException("The saved user could not be reloaded."));

        return createAuthResponse(persisted, refreshTokenService.issue(persisted));
    }

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());

        // BCrypt only processes the first 72 UTF-8 bytes; reject longer input instead of truncating it.
        if (request.senha().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new InvalidCredentialsException();
        }

        try {
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.senha())
            );
        } catch (AuthenticationException exception) {
            throw new InvalidCredentialsException();
        }

        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(email)
            .filter(Usuario::estaAtivo)
            .orElseThrow(InvalidCredentialsException::new);

        if (usuario.getEmailVerificadoEm() == null) {
            throw ApiException.forbidden(
                "EMAIL_NOT_VERIFIED",
                "Confirme seu endereço de e-mail antes de entrar no VIGORA."
            );
        }

        return createAuthResponse(usuario, refreshTokenService.issue(usuario));
    }

    public AuthResponse refresh(RefreshRequest request) {
        RefreshTokenService.RotatedRefreshToken rotated =
            refreshTokenService.rotate(request.refreshToken());
        return createAuthResponse(rotated.usuario(), rotated.rawToken());
    }

    public void logout(String refreshToken) {
        refreshTokenService.revoke(refreshToken);
    }

    private AuthResponse createAuthResponse(Usuario usuario, String refreshToken) {
        return new AuthResponse(
            jwtTokenService.generateAccessToken(usuario),
            "Bearer",
            jwtTokenService.accessTokenExpiresInSeconds(),
            refreshToken,
            UserResponse.from(usuario)
        );
    }


    private void rejectDuplicateEmail(String email) {
        Usuario existing = usuarioRepository.findByEmailIgnoreCase(email).orElse(null);
        if (existing != null
                && existing.estaAtivo()
                && existing.getEmailVerificadoEm() == null) {
            throw ApiException.conflict(
                "EMAIL_VERIFICATION_PENDING",
                "Já existe um cadastro aguardando a confirmação deste e-mail. Solicite um novo link para concluir o cadastro."
            );
        }

        throw new EmailAlreadyRegisteredException();
    }

    private String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }
}
