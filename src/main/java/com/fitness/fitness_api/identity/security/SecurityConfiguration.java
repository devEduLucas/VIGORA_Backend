package com.fitness.fitness_api.identity.security;

import tools.jackson.databind.json.JsonMapper;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

@Configuration
@EnableMethodSecurity
public class SecurityConfiguration {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }

    @Bean
    DaoAuthenticationProvider daoAuthenticationProvider(
            UsuarioDetailsService usuarioDetailsService,
            PasswordEncoder passwordEncoder) {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider(usuarioDetailsService);
        provider.setPasswordEncoder(passwordEncoder);
        provider.setHideUserNotFoundExceptions(true);
        return provider;
    }

    @Bean
    AuthenticationManager authenticationManager(DaoAuthenticationProvider provider) {
        return new org.springframework.security.authentication.ProviderManager(provider);
    }

    @Bean
    JwtAuthenticationConverter jwtAuthenticationConverter() {
        JwtGrantedAuthoritiesConverter authoritiesConverter = new JwtGrantedAuthoritiesConverter();
        authoritiesConverter.setAuthoritiesClaimName("authorities");
        authoritiesConverter.setAuthorityPrefix("");

        JwtAuthenticationConverter converter = new JwtAuthenticationConverter();
        converter.setJwtGrantedAuthoritiesConverter(authoritiesConverter);
        return converter;
    }

    @Bean
    UrlBasedCorsConfigurationSource corsConfigurationSource(CorsProperties properties) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(properties.allowedOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        cors.setExposedHeaders(List.of("Retry-After", "Content-Disposition"));
        cors.setAllowCredentials(false);
        cors.setMaxAge(Duration.ofHours(1));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }

    @Bean
    SecurityFilterChain securityFilterChain(
            org.springframework.security.config.annotation.web.builders.HttpSecurity http,
            JwtDecoder jwtDecoder,
            JwtAuthenticationConverter jwtAuthenticationConverter,
            UrlBasedCorsConfigurationSource corsConfigurationSource,
            JsonMapper jsonMapper) throws Exception {

        return http
            .csrf(csrf -> csrf.disable())
            .cors(cors -> cors.configurationSource(corsConfigurationSource))
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(exceptions -> exceptions
                .authenticationEntryPoint((request, response, exception) ->
                    writeSecurityProblem(jsonMapper, response, HttpStatus.UNAUTHORIZED,
                        "Não autenticado", "Autenticação necessária para acessar este recurso."))
                .accessDeniedHandler((request, response, exception) ->
                    writeAccessDeniedProblem(jsonMapper, response)))
            .authorizeHttpRequests(authorize -> authorize
                .requestMatchers(
                    "/api/v1/auth/register",
                    "/api/v1/auth/login",
                    "/api/v1/auth/refresh",
                    "/api/v1/auth/logout",
                    "/api/v1/auth/password/forgot",
                    "/api/v1/auth/password/reset",
                    "/api/v1/auth/email/verification/request",
                    "/api/v1/auth/email/verification/confirm",
                    "/api/v1/auth/google/login",
                    "/api/v1/auth/google/register",
                    "/api/v1/auth/email/verification/link",
                    "/actuator/health"
                ).permitAll()
                .requestMatchers(HttpMethod.POST, "/api/v1/users/me/consents").authenticated()
                .anyRequest().access((authentication, context) -> {
                    var current = authentication.get();
                    if (!(current instanceof JwtAuthenticationToken jwtAuthentication)) {
                        return new AuthorizationDecision(false);
                    }
                    Boolean verified = jwtAuthentication.getToken().getClaim("email_verified");
                    // Missing claim keeps already-issued pre-enforcement access tokens working
                    // until they expire. All new tokens explicitly carry true or false.
                    return new AuthorizationDecision(verified == null || Boolean.TRUE.equals(verified));
                }))
            .oauth2ResourceServer(resourceServer -> resourceServer
                .authenticationEntryPoint((request, response, exception) ->
                    writeSecurityProblem(jsonMapper, response, HttpStatus.UNAUTHORIZED,
                        "Não autenticado", "Autenticação necessária para acessar este recurso."))
                .accessDeniedHandler((request, response, exception) ->
                    writeAccessDeniedProblem(jsonMapper, response))
                .jwt(jwt -> jwt
                    .decoder(jwtDecoder)
                    .jwtAuthenticationConverter(jwtAuthenticationConverter)))
            .build();
    }

    private static void writeAccessDeniedProblem(
            JsonMapper jsonMapper,
            jakarta.servlet.http.HttpServletResponse response) throws IOException {

        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof JwtAuthenticationToken jwtAuthentication
                && Boolean.FALSE.equals(jwtAuthentication.getToken().getClaim("email_verified"))) {
            ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.FORBIDDEN,
                "Confirme seu endereço de e-mail antes de continuar no VIGORA."
            );
            problem.setTitle("E-mail não confirmado");
            problem.setProperty("code", "EMAIL_NOT_VERIFIED");
            response.setStatus(HttpStatus.FORBIDDEN.value());
            response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
            jsonMapper.writeValue(response.getOutputStream(), problem);
            return;
        }

        writeSecurityProblem(
            jsonMapper, response, HttpStatus.FORBIDDEN,
            "Acesso negado", "Você não possui permissão para executar esta ação."
        );
    }

    private static void writeSecurityProblem(
            JsonMapper jsonMapper,
            jakarta.servlet.http.HttpServletResponse response,
            HttpStatus status,
            String title,
            String detail) throws IOException {

        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        problem.setProperty("code", status == HttpStatus.UNAUTHORIZED
            ? "AUTHENTICATION_REQUIRED" : "ACCESS_DENIED");

        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
        jsonMapper.writeValue(response.getOutputStream(), problem);
    }
}
