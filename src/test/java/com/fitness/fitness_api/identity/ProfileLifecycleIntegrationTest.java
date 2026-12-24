package com.fitness.fitness_api.identity;

import com.fitness.fitness_api.identity.dto.ProfileDtos.*;
import com.fitness.fitness_api.identity.service.AccountService;
import com.fitness.fitness_api.identity.service.ProfileService;
import com.fitness.fitness_api.shared.api.ApiException;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class ProfileLifecycleIntegrationTest {

    @Autowired private ProfileService profiles;
    @Autowired private AccountService accounts;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    @Transactional
    void staleAccessTokenCannotReadOrWriteProfileDataAfterAccountDeletion() {
        UUID userId = createVerifiedUser();

        // Simulate an access token that has not reached its normal expiry yet.
        // Every profile route must still reject the deleted account.
        accounts.delete(userId, "SenhaForte123!");

        assertProblem("USER_NOT_FOUND", () -> profiles.get(userId));
        assertProblem("USER_NOT_FOUND", () -> profiles.update(userId,
            new ProfileUpdateRequest(LocalDate.of(1995, 5, 10), new BigDecimal("180.00"),
                "MODERADO", "America/Sao_Paulo")));
        assertProblem("USER_NOT_FOUND", () -> profiles.addMeasure(userId,
            new MeasureRequest(Instant.now(), new BigDecimal("80.00"), null, null, null, null, null, null)));
        assertProblem("USER_NOT_FOUND", () -> profiles.measures(userId, 0, 20));

        ObjectiveRequest objective = new ObjectiveRequest(
            "GERAL", "CONSISTENCIA", "Objetivo após exclusão", LocalDate.now(), null);
        assertProblem("USER_NOT_FOUND", () -> profiles.addObjective(userId, objective));
        assertProblem("USER_NOT_FOUND", () -> profiles.objectives(userId));
        assertProblem("OBJECTIVE_NOT_FOUND", () -> profiles.objectiveStatus(
            userId, UUID.randomUUID(), new ObjectiveStatusRequest("CONCLUIDO")));

        RestrictionRequest restriction = new RestrictionRequest(
            "PREFERENCIA", "Sem lactose", "Preferência de teste");
        assertProblem("USER_NOT_FOUND", () -> profiles.addRestriction(userId, restriction));
        assertProblem("USER_NOT_FOUND", () -> profiles.restrictions(userId));
        assertProblem("RESTRICTION_NOT_FOUND", () -> profiles.deleteRestriction(userId, UUID.randomUUID()));

        ConsentRequest consent = new ConsentRequest(
            "PRIVACIDADE", "1.0", "Teste de consentimento", true, "APLICATIVO");
        assertProblem("USER_NOT_FOUND", () -> profiles.addConsent(userId, consent));
        assertProblem("USER_NOT_FOUND", () -> profiles.consents(userId));
        assertProblem("CONSENT_NOT_FOUND", () -> profiles.revokeConsent(userId, UUID.randomUUID()));

        assertEquals(0, count("perfis", "usuario_id", userId));
        assertEquals(0, count("medidas_corporais", "usuario_id", userId));
        assertEquals(0, count("objetivos_usuario", "usuario_id", userId));
        assertEquals(0, count("restricoes_alimentares", "usuario_id", userId));
        assertEquals(0, count("consentimentos_usuario", "usuario_id", userId));
    }

    private UUID createVerifiedUser() {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO usuarios (
                id, nome_completo, email, senha_hash, status, email_verificado_em
            )
            VALUES (UUID_TO_BIN(?), 'Profile Lifecycle Test', ?, ?, 'ATIVO', CURRENT_TIMESTAMP(6))
            """, id.toString(), "profile-lifecycle-" + id + "@vigora.invalid",
            passwordEncoder.encode("SenhaForte123!"));
        return id;
    }

    private int count(String table, String column, UUID userId) {
        return jdbc.queryForObject(
            "SELECT COUNT(*) FROM " + table + " WHERE " + column + "=UUID_TO_BIN(?)",
            Integer.class, userId.toString());
    }

    private void assertProblem(String expectedCode, org.junit.jupiter.api.function.Executable action) {
        ApiException exception = assertThrows(ApiException.class, action);
        assertEquals(expectedCode, exception.getCode());
        assertEquals(404, exception.getStatus().value());
    }
}
