package com.fitness.fitness_api.identity.security;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

@Component
public class ClientAddressResolver {
    private final AuthRateLimitProperties properties;

    public ClientAddressResolver(AuthRateLimitProperties properties) {
        this.properties = properties;
    }

    public String resolve(HttpServletRequest request) {
        if (properties.trustForwardedFor()) {
            String forwarded = request.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                String firstAddress = forwarded.split(",", 2)[0].trim();
                if (!firstAddress.isBlank() && firstAddress.length() <= 64) {
                    return firstAddress;
                }
            }
        }

        String remoteAddress = request.getRemoteAddr();
        return remoteAddress == null || remoteAddress.isBlank() ? "unknown" : remoteAddress;
    }
}
