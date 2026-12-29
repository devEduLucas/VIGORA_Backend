package com.fitness.fitness_api;

import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import jakarta.persistence.EntityManager;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PrivateCatalogCrudHttpIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JsonMapper jsonMapper;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private EntityManager entityManager;

    @Test
    @Transactional
    void realUsersCanManageOnlyTheirPrivateExercisesVariationsAndFoods() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        String ownerToken = registerAndGetAccessToken(
            "catalog-owner-" + suffix + "@vigora.invalid", "198.51.100.101");
        String otherToken = registerAndGetAccessToken(
            "catalog-other-" + suffix + "@vigora.invalid", "198.51.100.102");

        mockMvc.perform(get("/api/v1/exercises")
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .param("page", "not-a-number"))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        mockMvc.perform(post("/api/v1/nutrition/foods")
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Invalid nested list","baseMeasure":"G","nutrients":[null]}
                    """))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        UUID equipmentId = UUID.fromString(jdbc.queryForObject("""
            SELECT BIN_TO_UUID(id) FROM equipamentos
            WHERE ativo = TRUE ORDER BY codigo LIMIT 1
            """, String.class));

        UUID officialExerciseId = UUID.fromString(jdbc.queryForObject("""
            SELECT BIN_TO_UUID(id) FROM exercicios
            WHERE proprietario_usuario_id IS NULL AND status='ATIVO' AND excluido_em IS NULL
            ORDER BY nome LIMIT 1
            """, String.class));
        UpdateExerciseRequest officialExerciseUpdate = new UpdateExerciseRequest(
            "Must not change", "must-not-change-" + suffix, null, "FORCA", "INICIANTE");
        mockMvc.perform(put("/api/v1/exercises/" + officialExerciseId)
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(officialExerciseUpdate)))
            .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/exercises/" + officialExerciseId)
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken)))
            .andExpect(status().isNotFound());

        CreateExerciseRequest exerciseRequest = new CreateExerciseRequest(
            "HTTP Private Exercise", "http-private-" + suffix.substring(0, 12),
            "Initial description", "FORCA", "INICIANTE");
        MvcResult createdExercise = mockMvc.perform(post("/api/v1/exercises")
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(exerciseRequest)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID exerciseId = UUID.fromString(jsonMapper.readTree(createdExercise.getResponse().getContentAsString())
            .get("id").asString());

        mockMvc.perform(get("/api/v1/exercises/" + exerciseId)
                .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
            .andExpect(status().isNotFound());

        UpdateExerciseRequest exerciseUpdate = new UpdateExerciseRequest(
            "HTTP Private Exercise Updated", "http-private-updated-" + suffix.substring(0, 12),
            "Updated description", "FORCA", "AVANCADO");
        mockMvc.perform(put("/api/v1/exercises/" + exerciseId)
                .header(HttpHeaders.AUTHORIZATION, bearer(otherToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(exerciseUpdate)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("EXERCISE_NOT_FOUND"));

        mockMvc.perform(put("/api/v1/exercises/" + exerciseId)
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(exerciseUpdate)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("HTTP Private Exercise Updated"));

        mockMvc.perform(post("/api/v1/exercises/" + exerciseId + "/variations")
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {"name":"Invalid variation","slug":"invalid-variation","mainEquipmentId":"%s","muscles":[null]}
                    """.formatted(equipmentId)))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));

        CreateVariationRequest variationRequest = new CreateVariationRequest(
            "HTTP Dumbbell Variation", "http-dumbbell-" + suffix.substring(0, 12),
            null, "Stable form", "INTERMEDIARIO", equipmentId, List.of(), List.of());
        MvcResult createdVariation = mockMvc.perform(post("/api/v1/exercises/" + exerciseId + "/variations")
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(variationRequest)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID variationId = UUID.fromString(jsonMapper.readTree(createdVariation.getResponse().getContentAsString())
            .get("id").asString());

        UpdateVariationRequest variationUpdate = new UpdateVariationRequest(
            "HTTP Dumbbell Variation Updated", "http-dumbbell-updated-" + suffix.substring(0, 12),
            "Updated notes", "Updated form", "AVANCADO", equipmentId, List.of(), List.of());
        mockMvc.perform(put("/api/v1/exercises/" + exerciseId + "/variations/" + variationId)
                .header(HttpHeaders.AUTHORIZATION, bearer(otherToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(variationUpdate)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("VARIATION_NOT_FOUND"));

        mockMvc.perform(put("/api/v1/exercises/" + exerciseId + "/variations/" + variationId)
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(variationUpdate)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("HTTP Dumbbell Variation Updated"));

        mockMvc.perform(delete("/api/v1/exercises/" + exerciseId + "/variations/" + variationId)
                .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
            .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/exercises/" + exerciseId + "/variations/" + variationId)
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken)))
            .andExpect(status().isNoContent());
        mockMvc.perform(get("/api/v1/exercises/" + exerciseId)
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.variations").isEmpty());

        UUID officialFoodId = UUID.fromString(jdbc.queryForObject("""
            SELECT BIN_TO_UUID(id) FROM alimentos
            WHERE proprietario_usuario_id IS NULL AND status='ATIVO' AND excluido_em IS NULL
            ORDER BY nome LIMIT 1
            """, String.class));
        CreateFoodRequest officialFoodUpdate = foodRequest("Cannot change official food " + suffix, "999");
        mockMvc.perform(put("/api/v1/nutrition/foods/" + officialFoodId)
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(officialFoodUpdate)))
            .andExpect(status().isNotFound());
        mockMvc.perform(delete("/api/v1/nutrition/foods/" + officialFoodId)
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken)))
            .andExpect(status().isNotFound());

        CreateFoodRequest createFoodRequest = foodRequest("HTTP private food " + suffix, "100");
        MvcResult createdFood = mockMvc.perform(post("/api/v1/nutrition/foods")
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(createFoodRequest)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID foodId = UUID.fromString(jsonMapper.readTree(createdFood.getResponse().getContentAsString())
            .get("id").asString());

        mockMvc.perform(get("/api/v1/nutrition/foods/" + foodId)
                .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
            .andExpect(status().isNotFound());

        CreateFoodRequest foodUpdate = foodRequest("HTTP private food updated " + suffix, "225");
        mockMvc.perform(put("/api/v1/nutrition/foods/" + foodId)
                .header(HttpHeaders.AUTHORIZATION, bearer(otherToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(foodUpdate)))
            .andExpect(status().isNotFound())
            .andExpect(jsonPath("$.code").value("FOOD_NOT_FOUND"));

        mockMvc.perform(put("/api/v1/nutrition/foods/" + foodId)
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(foodUpdate)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value(foodUpdate.name()));

        mockMvc.perform(delete("/api/v1/nutrition/foods/" + foodId)
                .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
            .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/nutrition/foods/" + foodId)
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken)))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/nutrition/foods/" + foodId)
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken)))
            .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/exercises/" + exerciseId)
                .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
            .andExpect(status().isNotFound());

        mockMvc.perform(delete("/api/v1/exercises/" + exerciseId)
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken)))
            .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/v1/exercises/" + exerciseId)
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken)))
            .andExpect(status().isNotFound());
    }

    private String registerAndGetAccessToken(String email, String ip) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/auth/register")
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of(
                    "nomeCompleto", "Private Catalog HTTP User",
                    "email", email,
                    "senha", "StrongPassword123!"
                ))))
            .andExpect(status().isCreated())
            .andReturn();

        String refreshToken = jsonMapper.readTree(result.getResponse().getContentAsString())
            .get("refreshToken").asString();
        jdbc.update(
            "UPDATE usuarios SET email_verificado_em = UTC_TIMESTAMP(6) WHERE email = ?",
            email
        );
        entityManager.flush();
        entityManager.clear();

        MvcResult refreshed = mockMvc.perform(post("/api/v1/auth/refresh")
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of("refreshToken", refreshToken))))
            .andExpect(status().isOk())
            .andReturn();

        return jsonMapper.readTree(refreshed.getResponse().getContentAsString())
            .get("accessToken").asString();
    }

    private CreateFoodRequest foodRequest(String name, String calories) {
        return new CreateFoodRequest(name, "VIGORA HTTP", "CEREAIS", "COZIDO", "G", null,
            List.of(
                new NutrientInput("ENERGY_KCAL", new BigDecimal(calories)),
                new NutrientInput("PROTEIN_G", new BigDecimal("10")),
                new NutrientInput("CARBOHYDRATE_G", new BigDecimal("60")),
                new NutrientInput("TOTAL_FAT_G", new BigDecimal("5")),
                new NutrientInput("FIBER_G", new BigDecimal("8")),
                new NutrientInput("SODIUM_MG", new BigDecimal("10"))
            ),
            List.of(new PortionInput("100 g", new BigDecimal("100"), "G",
                new BigDecimal("100"), null, true)));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
