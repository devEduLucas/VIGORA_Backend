package com.fitness.fitness_api.identity.security;

import com.fitness.fitness_api.identity.domain.Papel;
import com.fitness.fitness_api.identity.domain.Permissao;
import com.fitness.fitness_api.identity.domain.Usuario;
import com.fitness.fitness_api.identity.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class UsuarioDetailsService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        Usuario usuario = usuarioRepository.findByEmailIgnoreCase(email)
            .orElseThrow(() -> new UsernameNotFoundException("Invalid credentials"));

        Set<SimpleGrantedAuthority> authorities = new LinkedHashSet<>();

        for (Papel papel : usuario.getPapeis()) {
            authorities.add(new SimpleGrantedAuthority("ROLE_" + papel.getCodigo()));
            for (Permissao permissao : papel.getPermissoes()) {
                authorities.add(new SimpleGrantedAuthority(permissao.getCodigo()));
            }
        }

        return new UsuarioPrincipal(
            usuario.getId(),
            usuario.getEmail(),
            usuario.getSenhaHash(),
            usuario.estaAutenticavel(),
            authorities
        );
    }
}
