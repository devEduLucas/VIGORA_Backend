package com.fitness.fitness_api.identity.dto;

import com.fitness.fitness_api.identity.domain.Papel;
import com.fitness.fitness_api.identity.domain.Permissao;
import com.fitness.fitness_api.identity.domain.Usuario;

import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;

public record UserResponse(
    UUID id,
    String nomeCompleto,
    String email,
    Set<String> papeis,
    Set<String> permissoes
) {
    public static UserResponse from(Usuario usuario) {
        Set<String> roleCodes = usuario.getPapeis().stream()
            .map(Papel::getCodigo)
            .collect(Collectors.toCollection(TreeSet::new));

        Set<String> permissionCodes = usuario.getPapeis().stream()
            .flatMap(papel -> papel.getPermissoes().stream())
            .map(Permissao::getCodigo)
            .collect(Collectors.toCollection(TreeSet::new));

        return new UserResponse(
            usuario.getId(),
            usuario.getNomeCompleto(),
            usuario.getEmail(),
            Set.copyOf(roleCodes),
            Set.copyOf(permissionCodes)
        );
    }
}
