package com.fitness.fitness_api.identity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ApiAuthorizationHttpIntegrationTest {

    @Autowired private MockMvc mockMvc;

    @Test
    void privateProfileEndpointRejectsAnonymousRequestsWithProblemDetails() throws Exception {
        mockMvc.perform(get("/api/v1/users/me/profile"))
            .andExpect(status().isUnauthorized())
            .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
            .andExpect(jsonPath("$.code").value("AUTHENTICATION_REQUIRED"));
    }

    @Test
    void profileEndpointRejectsAuthenticatedUsersWithoutTheRequiredPermission() throws Exception {
        mockMvc.perform(get("/api/v1/users/me/profile")
                .with(jwt().jwt(jwt -> jwt.subject(UUID.randomUUID().toString()))))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void nutritionReadEndpointRejectsAValidTokenWithAnUnrelatedPermission() throws Exception {
        mockMvc.perform(get("/api/v1/nutrition/foods")
                .with(jwt().jwt(jwt -> jwt.subject(UUID.randomUUID().toString()))
                    .authorities(new SimpleGrantedAuthority("EXERCISE_READ"))))
            .andExpect(status().isForbidden())
            .andExpect(jsonPath("$.code").value("ACCESS_DENIED"));
    }

    @Test
    void exerciseCatalogIsAvailableToAnAuthenticatedUserWithReadPermission() throws Exception {
        mockMvc.perform(get("/api/v1/exercises")
                .param("page", "0")
                .param("size", "1")
                .with(jwt().jwt(jwt -> jwt.subject(UUID.randomUUID().toString()))
                    .authorities(new SimpleGrantedAuthority("EXERCISE_READ"))))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON));
    }

    @Test
    void passwordRecoveryEndpointIsPublicButFailsClosedWhenMailIsNotConfigured() throws Exception {
        mockMvc.perform(post("/api/v1/auth/password/forgot")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"email":"unknown@example.com"}
                    """))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.code").value("PASSWORD_RESET_UNAVAILABLE"));
    }
}
