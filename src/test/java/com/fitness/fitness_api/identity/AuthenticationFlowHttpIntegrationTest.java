package com.fitness.fitness_api.identity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import jakarta.persistence.EntityManager;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthenticationFlowHttpIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JsonMapper jsonMapper;
    @Autowired private JdbcTemplate jdbcTemplate;
    @Autowired private EntityManager entityManager;


    @Test
    void emailVerificationConfirmationEndpointIsPublicAndRejectsInvalidTokens() throws Exception {
        mockMvc.perform(post("/api/v1/auth/email/verification/confirm")
                .with(request -> {
                    request.setRemoteAddr("198.51.100.93");
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(java.util.Map.of("token", "A".repeat(43)))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_EMAIL_VERIFICATION_TOKEN"));
    }

    @Test
    void registerRejectsPasswordsShorterThanEightCharacters() throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                .with(request -> {
                    request.setRemoteAddr("198.51.100.92");
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(java.util.Map.of(
                    "nomeCompleto", "Short Password User",
                    "email", "short-password-" + UUID.randomUUID() + "@vigora.invalid",
                    "senha", "Senha7!"
                ))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"))
            .andExpect(jsonPath("$.errors.senha")
                .value("A senha deve ter entre 8 e 72 caracteres."));
    }

    @Test
    @Transactional
    void registerLoginRefreshAndReplayProtectionWorkThroughTheRealHttpSecurityChain() throws Exception {
        String email = "http-flow-" + UUID.randomUUID() + "@vigora.invalid";
        String password = "Senha8!a";
        String clientIp = "198.51.100.91";

        MvcResult registration = mockMvc.perform(post("/api/v1/auth/register")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(java.util.Map.of(
                    "nomeCompleto", "HTTP Integration User",
                    "email", email,
                    "senha", password
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.accessToken").isNotEmpty())
            .andExpect(jsonPath("$.refreshToken").isNotEmpty())
            .andReturn();

        String registeredAccessToken = jsonMapper
            .readTree(registration.getResponse().getContentAsString())
            .get("accessToken").asString();
        String registrationRefreshToken = jsonMapper
            .readTree(registration.getResponse().getContentAsString())
            .get("refreshToken").asString();

        // A second signup with the same unverified email resumes confirmation;
        // it must not create another account or overwrite the first password.
        mockMvc.perform(post("/api/v1/auth/register")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(java.util.Map.of(
                    "nomeCompleto", "Different Name",
                    "email", email,
                    "senha", "OutraSenha8!"
                ))))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("EMAIL_VERIFICATION_PENDING"));

        // A newly registered password account is authenticated only for recording consent
        // until its e-mail has been verified.
        mockMvc.perform(get("/api/v1/exercises")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + registeredAccessToken)
                .param("page", "0")
                .param("size", "1"))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));

        mockMvc.perform(post("/api/v1/users/me/consents")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + registeredAccessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(java.util.Map.of(
                    "type", "ACEITE_TERMOS_E_PRIVACIDADE",
                    "termsVersion", "DRAFT-0.1",
                    "purpose", "Aceite dos Termos de Uso e ciência da Política de Privacidade do VIGORA.",
                    "accepted", true,
                    "source", "APP_MOBILE"
                ))))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/auth/login")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(java.util.Map.of(
                    "email", email,
                    "senha", password
                ))))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("EMAIL_NOT_VERIFIED"));

        jdbcTemplate.update(
            "UPDATE usuarios SET email_verificado_em = UTC_TIMESTAMP(6) WHERE email = ?",
            email
        );
        // The test transaction may still hold the newly registered unverified Usuario.
        entityManager.flush();
        entityManager.clear();

        MvcResult registrationRefresh = mockMvc.perform(post("/api/v1/auth/refresh")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(java.util.Map.of(
                    "refreshToken", registrationRefreshToken
                ))))
            .andExpect(status().isOk())
            .andReturn();

        String verifiedAccessToken = jsonMapper
            .readTree(registrationRefresh.getResponse().getContentAsString())
            .get("accessToken").asString();

        // Refresh after confirmation issues an access token carrying email_verified=true.
        mockMvc.perform(get("/api/v1/exercises")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + verifiedAccessToken)
                .param("page", "0")
                .param("size", "1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isArray());

        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(java.util.Map.of(
                    "email", email,
                    "senha", password
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.refreshToken").isNotEmpty())
            .andReturn();

        String originalRefreshToken = jsonMapper
            .readTree(login.getResponse().getContentAsString())
            .get("refreshToken").asString();

        MvcResult refresh = mockMvc.perform(post("/api/v1/auth/refresh")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(java.util.Map.of(
                    "refreshToken", originalRefreshToken
                ))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.refreshToken").isNotEmpty())
            .andReturn();

        String rotatedRefreshToken = jsonMapper
            .readTree(refresh.getResponse().getContentAsString())
            .get("refreshToken").asString();
        assertNotEquals(originalRefreshToken, rotatedRefreshToken);

        String refreshedAccessToken = jsonMapper
            .readTree(refresh.getResponse().getContentAsString())
            .get("accessToken").asString();

        // Verify the access token issued by refresh carries the current USER
        // authorities and can read every dashboard endpoint used by the mobile app.
        mockMvc.perform(get("/api/v1/users/me/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshedAccessToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.userId").isNotEmpty());

        mockMvc.perform(get("/api/v1/workouts")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshedAccessToken)
                .param("page", "0")
                .param("size", "5"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isArray());

        mockMvc.perform(get("/api/v1/training-sessions")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshedAccessToken)
                .param("page", "0")
                .param("size", "5"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isArray());

        mockMvc.perform(get("/api/v1/nutrition/summary/daily")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshedAccessToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.date").isNotEmpty());

        mockMvc.perform(post("/api/v1/auth/refresh")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(java.util.Map.of(
                    "refreshToken", originalRefreshToken
                ))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));

        // Reusing a revoked token revokes its entire family, including the rotated token.
        mockMvc.perform(post("/api/v1/auth/refresh")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(java.util.Map.of(
                    "refreshToken", rotatedRefreshToken
                ))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));
    }
}
