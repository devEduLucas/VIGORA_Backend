package com.fitness.fitness_api.identity.service;

import com.fitness.fitness_api.identity.domain.Papel;
import com.fitness.fitness_api.identity.domain.Permissao;
import com.fitness.fitness_api.identity.domain.Usuario;
import com.fitness.fitness_api.identity.security.JwtProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Set;
import java.util.TreeSet;

@Service
@RequiredArgsConstructor
public class JwtTokenService {

    private final JwtEncoder jwtEncoder;
    private final JwtProperties properties;

    public String generateAccessToken(Usuario usuario) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(properties.accessTokenTtl());

        Set<String> roles = new TreeSet<>();
        Set<String> authorities = new TreeSet<>();

        for (Papel papel : usuario.getPapeis()) {
            roles.add(papel.getCodigo());
            authorities.add("ROLE_" + papel.getCodigo());
            for (Permissao permissao : papel.getPermissoes()) {
                authorities.add(permissao.getCodigo());
            }
        }

        JwtClaimsSet claims = JwtClaimsSet.builder()
            .issuer(properties.issuer())
            .issuedAt(issuedAt)
            .expiresAt(expiresAt)
            .subject(usuario.getId().toString())
            .claim("roles", roles)
            .claim("authorities", authorities)
            .claim("email_verified", usuario.getEmailVerificadoEm() != null)
            .build();

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
    }

    public long accessTokenExpiresInSeconds() {
        return properties.accessTokenTtl().toSeconds();
    }
}
