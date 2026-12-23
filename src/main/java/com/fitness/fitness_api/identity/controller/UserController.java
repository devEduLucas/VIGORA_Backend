package com.fitness.fitness_api.identity.controller;

import com.fitness.fitness_api.identity.domain.Usuario;
import com.fitness.fitness_api.identity.dto.UserResponse;
import com.fitness.fitness_api.identity.exception.IdentityExceptions.UserNotFoundException;
import com.fitness.fitness_api.identity.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
public class UserController {

    private final UsuarioRepository usuarioRepository;

    @GetMapping("/me")
    @PreAuthorize("hasAuthority('USER_READ_SELF')")
    @Transactional(readOnly = true)
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        UUID userId = UUID.fromString(jwt.getSubject());
        Usuario usuario = usuarioRepository.buscarPorIdComPermissoes(userId)
            .orElseThrow(UserNotFoundException::new);
        return UserResponse.from(usuario);
    }
}
