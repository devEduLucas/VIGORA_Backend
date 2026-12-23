package com.fitness.fitness_api.identity.service;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;

@Service
public class AuthorizationService {

    public boolean hasPermission(Authentication authentication, String permissionCode) {
        if (authentication == null || !authentication.isAuthenticated()) {
            return false;
        }

        return authentication.getAuthorities().stream()
            .anyMatch(authority -> authority.getAuthority().equals(permissionCode));
    }

    public void requirePermission(Authentication authentication, String permissionCode) {
        if (!hasPermission(authentication, permissionCode)) {
            throw new AccessDeniedException("Permission denied.");
        }
    }
}
