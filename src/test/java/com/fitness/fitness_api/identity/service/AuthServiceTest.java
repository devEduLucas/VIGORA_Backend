package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.domain.Papel;
import com.fitness.fitness_api.identity.domain.Permissao;
import com.fitness.fitness_api.identity.domain.Usuario;
import com.fitness.fitness_api.identity.dto.LoginRequest;
import com.fitness.fitness_api.identity.dto.RegisterRequest;
import com.fitness.fitness_api.identity.exception.IdentityExceptions.EmailAlreadyRegisteredException;
import com.fitness.fitness_api.identity.exception.IdentityExceptions.InvalidCredentialsException;
import com.fitness.fitness_api.identity.repository.PapelRepository;
import com.fitness.fitness_api.identity.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.LinkedHashSet;
import java.util.Optional;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import com.fitness.fitness_api.shared.api.ApiException;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock private UsuarioRepository usuarioRepository;
    @Mock private PapelRepository papelRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtTokenService jwtTokenService;
    @Mock private RefreshTokenService refreshTokenService;

    @InjectMocks private AuthService authService;

    @Test
    void registerCreatesUserWithEncodedPasswordAndDefaultRole() {
        RegisterRequest request = new RegisterRequest(
            "Eduardo Lucas", " EDUARDO@EXAMPLE.COM ", "SenhaForte123!"
        );
        Papel userRole = new Papel();
        userRole.setCodigo("USER");

        Permissao permission = new Permissao();
        permission.setCodigo("USER_READ_SELF");
        userRole.setPermissoes(new LinkedHashSet<>(Set.of(permission)));

        AtomicReference<Usuario> persisted = new AtomicReference<>();
        when(usuarioRepository.existsByEmailIgnoreCase("eduardo@example.com")).thenReturn(false);
        when(papelRepository.findByCodigo("USER")).thenReturn(Optional.of(userRole));
        when(passwordEncoder.encode(request.senha())).thenReturn("$2a$12$encoded");
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            persisted.set(saved);
            return saved;
        });
        when(usuarioRepository.findByEmailIgnoreCase("eduardo@example.com"))
            .thenAnswer(invocation -> Optional.ofNullable(persisted.get()));
        when(refreshTokenService.issue(any(Usuario.class))).thenReturn("opaque-refresh-token");
        when(jwtTokenService.generateAccessToken(any(Usuario.class))).thenReturn("signed-access-token");
        when(jwtTokenService.accessTokenExpiresInSeconds()).thenReturn(900L);

        var response = authService.register(request);

        assertEquals("eduardo@example.com", persisted.get().getEmail());
        assertEquals("$2a$12$encoded", persisted.get().getSenhaHash());
        assertEquals("USER", persisted.get().getPapeis().iterator().next().getCodigo());
        assertEquals("signed-access-token", response.accessToken());
        assertEquals("opaque-refresh-token", response.refreshToken());
        assertEquals(Set.of("USER_READ_SELF"), response.usuario().permissoes());
        assertTrue(response.usuario().papeis().contains("USER"));
        verify(usuarioRepository).saveAndFlush(any(Usuario.class));
    }

    @Test
    void registerRejectsDuplicateEmailBeforeEncodingPassword() {
        when(usuarioRepository.existsByEmailIgnoreCase("eduardo@example.com")).thenReturn(true);

        assertThrows(EmailAlreadyRegisteredException.class, () ->
            authService.register(new RegisterRequest(
                "Eduardo Lucas", "eduardo@example.com", "SenhaForte123!"
            ))
        );

        verify(passwordEncoder, never()).encode(any());
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void registerReturnsPendingVerificationForAnExistingUnverifiedAccount() {
        Usuario pending = new Usuario();
        pending.setStatus(com.fitness.fitness_api.identity.domain.UsuarioStatus.ATIVO);
        pending.setEmail("eduardo@example.com");
        when(usuarioRepository.existsByEmailIgnoreCase("eduardo@example.com")).thenReturn(true);
        when(usuarioRepository.findByEmailIgnoreCase("eduardo@example.com"))
            .thenReturn(Optional.of(pending));

        ApiException exception = assertThrows(ApiException.class, () ->
            authService.register(new RegisterRequest(
                "Different Name", "eduardo@example.com", "OutraSenha123!"
            ))
        );

        assertEquals("EMAIL_VERIFICATION_PENDING", exception.getCode());
        assertEquals(409, exception.getStatus().value());
        verify(passwordEncoder, never()).encode(any());
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void registerKeepsVerifiedEmailsAsAlreadyRegistered() {
        Usuario verified = new Usuario();
        verified.setStatus(com.fitness.fitness_api.identity.domain.UsuarioStatus.ATIVO);
        verified.setEmail("eduardo@example.com");
        verified.setEmailVerificadoEm(LocalDateTime.now(ZoneOffset.UTC));
        when(usuarioRepository.existsByEmailIgnoreCase("eduardo@example.com")).thenReturn(true);
        when(usuarioRepository.findByEmailIgnoreCase("eduardo@example.com"))
            .thenReturn(Optional.of(verified));

        assertThrows(EmailAlreadyRegisteredException.class, () ->
            authService.register(new RegisterRequest(
                "Different Name", "eduardo@example.com", "OutraSenha123!"
            ))
        );

        verify(passwordEncoder, never()).encode(any());
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void loginIssuesTokensForValidCredentials() {
        Usuario usuario = new Usuario();
        usuario.setId(UUID.randomUUID());
        usuario.setNomeCompleto("Eduardo Lucas");
        usuario.setEmail("eduardo@example.com");
        usuario.setEmailVerificadoEm(LocalDateTime.now(ZoneOffset.UTC));

        Papel userRole = new Papel();
        userRole.setCodigo("USER");
        Permissao permission = new Permissao();
        permission.setCodigo("USER_READ_SELF");
        userRole.setPermissoes(new LinkedHashSet<>(Set.of(permission)));
        usuario.adicionarPapel(userRole);

        when(authenticationManager.authenticate(any())).thenReturn(
            org.springframework.security.authentication.UsernamePasswordAuthenticationToken.authenticated(
                "eduardo@example.com", null, java.util.List.of()
            )
        );
        when(usuarioRepository.findByEmailIgnoreCase("eduardo@example.com"))
            .thenReturn(Optional.of(usuario));
        when(refreshTokenService.issue(usuario)).thenReturn("rotated-refresh");
        when(jwtTokenService.generateAccessToken(usuario)).thenReturn("access-token");
        when(jwtTokenService.accessTokenExpiresInSeconds()).thenReturn(900L);

        var response = authService.login(new LoginRequest("EDUARDO@example.com", "SenhaForte123!"));

        assertEquals("access-token", response.accessToken());
        assertEquals("rotated-refresh", response.refreshToken());
        assertEquals("eduardo@example.com", response.usuario().email());
    }

    @Test
    void loginRejectsPasswordsBeyondBcryptByteLimitWithoutAuthenticating() {
        String password = "a".repeat(73);

        assertThrows(InvalidCredentialsException.class, () ->
            authService.login(new LoginRequest("eduardo@example.com", password))
        );

        verify(authenticationManager, never()).authenticate(any());
    }

    @Test
    void loginReturnsGenericFailureForInvalidCredentials() {
        when(authenticationManager.authenticate(any()))
            .thenThrow(new BadCredentialsException("user does not exist"));

        assertThrows(InvalidCredentialsException.class, () ->
            authService.login(new LoginRequest("unknown@example.com", "wrong-password"))
        );
    }

    @Test
    void registrationHandlesConcurrentDuplicateEmailAtDatabaseBoundary() {
        RegisterRequest request = new RegisterRequest(
            "Eduardo Lucas", "eduardo@example.com", "SenhaForte123!"
        );
        Papel userRole = new Papel();
        userRole.setCodigo("USER");

        when(usuarioRepository.existsByEmailIgnoreCase("eduardo@example.com")).thenReturn(false);
        when(papelRepository.findByCodigo("USER")).thenReturn(Optional.of(userRole));
        when(passwordEncoder.encode(request.senha())).thenReturn("$2a$12$encoded");
        when(usuarioRepository.saveAndFlush(any(Usuario.class)))
            .thenThrow(new DataIntegrityViolationException("duplicate"));

        assertThrows(EmailAlreadyRegisteredException.class, () -> authService.register(request));
    }
}
