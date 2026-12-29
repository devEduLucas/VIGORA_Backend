package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.domain.Papel;
import com.fitness.fitness_api.identity.domain.Permissao;
import com.fitness.fitness_api.identity.domain.Usuario;
import com.fitness.fitness_api.identity.domain.UsuarioStatus;
import com.fitness.fitness_api.identity.dto.GoogleAuthDtos.GoogleRegisterRequest;
import com.fitness.fitness_api.identity.exception.IdentityExceptions.EmailAlreadyRegisteredException;
import com.fitness.fitness_api.identity.repository.PapelRepository;
import com.fitness.fitness_api.identity.repository.ProfileRepository;
import com.fitness.fitness_api.identity.repository.UsuarioRepository;
import com.fitness.fitness_api.shared.api.ApiException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GoogleAuthServiceTest {

    @Mock private GoogleIdTokenVerifier tokenVerifier;
    @Mock private UsuarioRepository usuarioRepository;
    @Mock private PapelRepository papelRepository;
    @Mock private ProfileRepository profileRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private JwtTokenService jwtTokenService;
    @Mock private RefreshTokenService refreshTokenService;

    private GoogleAuthService service;

    @BeforeEach
    void setUp() {
        service = new GoogleAuthService(
            tokenVerifier, usuarioRepository, papelRepository, profileRepository,
            passwordEncoder, jwtTokenService, refreshTokenService
        );
    }

    @Test
    void loginFindsExistingAccountAndCompletesPendingEmailVerification() {
        GoogleIdTokenVerifier.VerifiedGoogleIdentity identity =
            new GoogleIdTokenVerifier.VerifiedGoogleIdentity("google-sub", "person@example.com", "Person Example");
        Usuario user = activeUser();
        when(tokenVerifier.verify("google-id-token")).thenReturn(identity);
        when(usuarioRepository.findByEmailIgnoreCase(identity.email())).thenReturn(Optional.of(user));
        when(refreshTokenService.issue(user)).thenReturn("refresh-token");
        when(jwtTokenService.generateAccessToken(user)).thenReturn("access-token");
        when(jwtTokenService.accessTokenExpiresInSeconds()).thenReturn(900L);

        var response = service.login("google-id-token");

        assertNotNull(user.getEmailVerificadoEm());
        assertEquals("access-token", response.accessToken());
        assertEquals("refresh-token", response.refreshToken());
        verify(usuarioRepository).saveAndFlush(user);
    }

    @Test
    void loginRejectsGoogleEmailWithoutAnExistingVigoraAccount() {
        when(tokenVerifier.verify("google-id-token")).thenReturn(
            new GoogleIdTokenVerifier.VerifiedGoogleIdentity("google-sub", "new@example.com", "New Person")
        );
        when(usuarioRepository.findByEmailIgnoreCase("new@example.com")).thenReturn(Optional.empty());

        ApiException exception = assertThrows(ApiException.class, () -> service.login("google-id-token"));

        assertEquals("GOOGLE_ACCOUNT_NOT_REGISTERED", exception.getCode());
        verify(refreshTokenService, never()).issue(any());
    }

    @Test
    void registrationCreatesVerifiedAccountAndRecordsLegalAcceptance() {
        GoogleIdTokenVerifier.VerifiedGoogleIdentity identity =
            new GoogleIdTokenVerifier.VerifiedGoogleIdentity("google-sub", "new@example.com", "New Person");
        Papel userRole = new Papel();
        userRole.setCodigo("USER");
        userRole.setPermissoes(new LinkedHashSet<>(Set.of(permission("USER_READ_SELF"))));
        when(tokenVerifier.verify("google-id-token")).thenReturn(identity);
        when(usuarioRepository.existsByEmailIgnoreCase(identity.email())).thenReturn(false);
        when(papelRepository.findByCodigo("USER")).thenReturn(Optional.of(userRole));
        when(passwordEncoder.encode(anyString())).thenReturn("$2a$12$unusable-password-hash");
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenAnswer(invocation -> {
            Usuario saved = invocation.getArgument(0);
            saved.setId(UUID.randomUUID());
            captureSavedUser.set(saved);
            return saved;
        });
        when(usuarioRepository.findByEmailIgnoreCase(identity.email())).thenAnswer(invocation ->
            Optional.ofNullable(captureSavedUser.get())
        );
        when(refreshTokenService.issue(any(Usuario.class))).thenReturn("refresh-token");
        when(jwtTokenService.generateAccessToken(any(Usuario.class))).thenReturn("access-token");
        when(jwtTokenService.accessTokenExpiresInSeconds()).thenReturn(900L);

        var response = service.register(new GoogleRegisterRequest("google-id-token", true));

        ArgumentCaptor<Usuario> userCaptor = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).saveAndFlush(userCaptor.capture());
        Usuario created = userCaptor.getValue();
        assertEquals("new@example.com", created.getEmail());
        assertEquals("New Person", created.getNomeCompleto());
        assertEquals(UsuarioStatus.ATIVO, created.getStatus());
        assertNotNull(created.getEmailVerificadoEm());
        assertEquals("USER", created.getPapeis().iterator().next().getCodigo());
        assertEquals("access-token", response.accessToken());
        verify(profileRepository).recordConsent(eq(created.getId()), argThat(consent ->
            consent.accepted()
                && "ACEITE_TERMOS_E_PRIVACIDADE".equals(consent.type())
                && "DRAFT-0.1".equals(consent.termsVersion())
                && "APP_MOBILE".equals(consent.source())
        ));
    }

    @Test
    void registrationRejectsEmailAlreadyOwnedByAnotherVigoraAccount() {
        when(tokenVerifier.verify("google-id-token")).thenReturn(
            new GoogleIdTokenVerifier.VerifiedGoogleIdentity("google-sub", "existing@example.com", "Existing User")
        );
        when(usuarioRepository.existsByEmailIgnoreCase("existing@example.com")).thenReturn(true);

        assertThrows(EmailAlreadyRegisteredException.class, () ->
            service.register(new GoogleRegisterRequest("google-id-token", true))
        );
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void registrationRejectsMissingLegalAcceptanceAtTheServiceBoundary() {
        assertThrows(ApiException.class, () ->
            service.register(new GoogleRegisterRequest("google-id-token", false))
        );
        verifyNoInteractions(tokenVerifier);
    }

    private final java.util.concurrent.atomic.AtomicReference<Usuario> captureSavedUser =
        new java.util.concurrent.atomic.AtomicReference<>();

    private static Usuario activeUser() {
        Usuario user = new Usuario();
        user.setId(UUID.randomUUID());
        user.setNomeCompleto("Existing Person");
        user.setEmail("person@example.com");
        user.setStatus(UsuarioStatus.ATIVO);
        Papel role = new Papel();
        role.setCodigo("USER");
        role.setPermissoes(new LinkedHashSet<>(Set.of(permission("USER_READ_SELF"))));
        user.adicionarPapel(role);
        return user;
    }

    private static Permissao permission(String code) {
        Permissao permission = new Permissao();
        permission.setCodigo(code);
        return permission;
    }
}
