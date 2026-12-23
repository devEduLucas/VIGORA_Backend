package com.fitness.fitness_api.identity;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthenticationFlowHttpIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JsonMapper jsonMapper;
    @Autowired private JdbcTemplate jdbc;
    @MockitoBean private JavaMailSender mailSender;

    @Test
    void registrationRequiresOneTimeEmailVerificationBeforeLoginAndRefresh() throws Exception {
        String email = "http-flow-" + UUID.randomUUID() + "@vigora.invalid";
        String password = "SenhaSegura123!";
        String clientIp = "198.51.100.91";

        mockMvc.perform(post("/api/v1/auth/register")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of(
                    "nomeCompleto", "HTTP Integration User",
                    "email", email,
                    "senha", password
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.emailVerificationRequired").value(true))
            .andExpect(jsonPath("$.accessToken").doesNotExist())
            .andExpect(jsonPath("$.refreshToken").doesNotExist());

        String verificationToken = latestVerificationToken();
        assertEquals(43, verificationToken.length());

        mockMvc.perform(post("/api/v1/auth/login")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of("email", email, "senha", password))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));

        mockMvc.perform(post("/api/v1/auth/email/verification/confirm")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of("token", verificationToken))))
            .andExpect(status().isNoContent());

        mockMvc.perform(post("/api/v1/auth/email/verification/confirm")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of("token", verificationToken))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_EMAIL_VERIFICATION_TOKEN"));

        var login = mockMvc.perform(post("/api/v1/auth/login")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of("email", email, "senha", password))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.refreshToken").isNotEmpty())
            .andReturn();

        String accessToken = jsonMapper.readTree(login.getResponse().getContentAsString())
            .get("accessToken").asString();
        String originalRefreshToken = jsonMapper.readTree(login.getResponse().getContentAsString())
            .get("refreshToken").asString();

        mockMvc.perform(get("/api/v1/exercises")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .param("page", "0")
                .param("size", "1")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                }))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.content").isArray());

        var refresh = mockMvc.perform(post("/api/v1/auth/refresh")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of("refreshToken", originalRefreshToken))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.refreshToken").isNotEmpty())
            .andReturn();

        String rotatedRefreshToken = jsonMapper
            .readTree(refresh.getResponse().getContentAsString())
            .get("refreshToken").asString();
        assertNotEquals(originalRefreshToken, rotatedRefreshToken);

        mockMvc.perform(post("/api/v1/auth/refresh")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of("refreshToken", originalRefreshToken))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));

        mockMvc.perform(post("/api/v1/auth/refresh")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of("refreshToken", rotatedRefreshToken))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.code").value("INVALID_REFRESH_TOKEN"));

        // The access JWT is still within its normal TTL, but the deleted account must no longer
        // be able to read or mutate personal data.
        mockMvc.perform(delete("/api/v1/users/me")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of("password", password))))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/users/me/profile")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));

        mockMvc.perform(post("/api/v1/users/me/measures")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of(
                    "measuredAt", java.time.Instant.now().toString(),
                    "weightKg", 80.0
                ))))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("USER_NOT_FOUND"));
    }

    @Test
    void resendInvalidatesPreviousLinkAndDoesNotRevealAccountState() throws Exception {
        String email = "email-resend-" + UUID.randomUUID() + "@vigora.invalid";
        String password = "SenhaSegura123!";
        String clientIp = "198.51.100.92";

        mockMvc.perform(post("/api/v1/auth/register")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of(
                    "nomeCompleto", "Email Resend User",
                    "email", email,
                    "senha", password
                ))))
            .andExpect(status().isCreated());

        String firstToken = latestVerificationToken();

        mockMvc.perform(post("/api/v1/auth/email/verification/request")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of("email", email))))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.message").isNotEmpty());

        String secondToken = latestVerificationToken();
        assertNotEquals(firstToken, secondToken);

        mockMvc.perform(post("/api/v1/auth/email/verification/confirm")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of("token", firstToken))))
            .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/auth/email/verification/confirm")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of("token", secondToken))))
            .andExpect(status().isNoContent());

        String unknownEmail = "unknown-" + UUID.randomUUID() + "@vigora.invalid";
        mockMvc.perform(post("/api/v1/auth/email/verification/request")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of("email", unknownEmail))))
            .andExpect(status().isAccepted())
            .andExpect(jsonPath("$.message").value(
                "Se houver uma conta pendente para este e-mail, enviaremos um novo link de verificação."));
    }

    @Test
    void initialSmtpFailureRollsBackPendingAccountCreation() throws Exception {
        String email = "smtp-failure-" + UUID.randomUUID() + "@vigora.invalid";
        org.mockito.Mockito.doThrow(new MailSendException("SMTP unavailable"))
            .when(mailSender).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));

        mockMvc.perform(post("/api/v1/auth/register")
                .with(request -> {
                    request.setRemoteAddr("198.51.100.93");
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of(
                    "nomeCompleto", "SMTP Failure User",
                    "email", email,
                    "senha", "SenhaSegura123!"
                ))))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.code").value("EMAIL_VERIFICATION_UNAVAILABLE"));

        Integer accounts = jdbc.queryForObject(
            "SELECT COUNT(*) FROM usuarios WHERE email = ?", Integer.class, email);
        Integer tokens = jdbc.queryForObject("""
            SELECT COUNT(*) FROM email_verification_tokens token
            JOIN usuarios usuario ON usuario.id = token.usuario_id
            WHERE usuario.email = ?
            """, Integer.class, email);
        assertEquals(0, accounts);
        assertEquals(0, tokens);
    }

    @Test
    void smtpFailureDuringResendKeepsPreviouslyIssuedLinkValid() throws Exception {
        String email = "smtp-resend-failure-" + UUID.randomUUID() + "@vigora.invalid";
        String clientIp = "198.51.100.94";

        mockMvc.perform(post("/api/v1/auth/register")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of(
                    "nomeCompleto", "SMTP Resend Failure User",
                    "email", email,
                    "senha", "SenhaSegura123!"
                ))))
            .andExpect(status().isCreated());

        String originalToken = latestVerificationToken();
        org.mockito.Mockito.doThrow(new MailSendException("SMTP unavailable"))
            .when(mailSender).send(org.mockito.ArgumentMatchers.any(SimpleMailMessage.class));

        mockMvc.perform(post("/api/v1/auth/email/verification/request")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of("email", email))))
            .andExpect(status().isAccepted());

        mockMvc.perform(post("/api/v1/auth/email/verification/confirm")
                .with(request -> {
                    request.setRemoteAddr(clientIp);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of("token", originalToken))))
            .andExpect(status().isNoContent());
    }

    private String latestVerificationToken() {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, atLeastOnce()).send(captor.capture());
        List<SimpleMailMessage> messages = captor.getAllValues();
        String body = messages.get(messages.size() - 1).getText();
        Matcher matcher = Pattern.compile("[?&]token=([A-Za-z0-9_-]{43})").matcher(body);
        assertTrue(matcher.find(), "Verification email must contain a 256-bit URL-safe token.");
        return matcher.group(1);
    }
}
