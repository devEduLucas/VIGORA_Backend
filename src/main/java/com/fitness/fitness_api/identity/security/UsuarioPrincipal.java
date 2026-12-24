package com.fitness.fitness_api.identity.security;

import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.UUID;

public final class UsuarioPrincipal implements UserDetails {

    private final UUID id;
    private final String email;
    private final String senhaHash;
    private final boolean autenticavel;
    private final Collection<? extends GrantedAuthority> authorities;

    public UsuarioPrincipal(UUID id, String email, String senhaHash, boolean autenticavel,
                            Collection<? extends GrantedAuthority> authorities) {
        this.id = id;
        this.email = email;
        this.senhaHash = senhaHash;
        this.autenticavel = autenticavel;
        this.authorities = authorities;
    }

    public UUID getId() {
        return id;
    }

    @Override
    public String getUsername() {
        return email;
    }

    @Override
    public String getPassword() {
        return senhaHash;
    }

    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        return authorities;
    }

    @Override
    public boolean isEnabled() {
        return autenticavel;
    }

    @Override
    public boolean isAccountNonLocked() {
        return autenticavel;
    }
}
