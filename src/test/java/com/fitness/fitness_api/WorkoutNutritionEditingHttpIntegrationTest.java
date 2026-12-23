package com.fitness.fitness_api;

import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import org.junit.jupiter.api.Test;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class WorkoutNutritionEditingHttpIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JsonMapper jsonMapper;
    @Autowired private JdbcTemplate jdbc;
    @PersistenceContext private EntityManager entityManager;
    @MockitoBean private JavaMailSender mailSender;

    @Test
    @Transactional
    void workoutAndNutritionUpdatesAreAuthenticatedOwnerScopedAndValidatedOverHttp() throws Exception {
        String suffix = UUID.randomUUID().toString().replace("-", "");
        String ownerToken = register("editing-owner-" + suffix + "@vigora.invalid", "198.51.100.121");
        String otherToken = register("editing-other-" + suffix + "@vigora.invalid", "198.51.100.122");

        List<UUID> variations = jdbc.query("""
            SELECT BIN_TO_UUID(id) FROM variacoes_exercicios
            WHERE proprietario_usuario_id IS NULL AND status='ATIVO' AND excluido_em IS NULL
            ORDER BY nome LIMIT 2
            """, (rs, row) -> UUID.fromString(rs.getString(1)));
        assertEquals(2, variations.size());

        CreateWorkoutRequest workoutRequest = new CreateWorkoutRequest("HTTP workout " + suffix, "Initial");
        MvcResult workoutResult = mockMvc.perform(post("/api/v1/workouts")
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(workoutRequest)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID workoutId = UUID.fromString(jsonMapper.readTree(workoutResult.getResponse().getContentAsString())
            .get("id").asString());

        MvcResult firstDayResult = mockMvc.perform(post("/api/v1/workouts/" + workoutId + "/days")
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(new CreateDayRequest("Day A", "Original notes"))))
            .andExpect(status().isCreated())
            .andReturn();
        UUID firstDayId = firstDayId(firstDayResult);

        MvcResult secondDayResult = mockMvc.perform(post("/api/v1/workouts/" + workoutId + "/days")
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(new CreateDayRequest("Day B", null))))
            .andExpect(status().isCreated())
            .andReturn();
        UUID secondDayId = dayIdAt(secondDayResult, 1);

        mockMvc.perform(get("/api/v1/workouts/" + workoutId)
                .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
            .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/workout-days/" + firstDayId)
                .header(HttpHeaders.AUTHORIZATION, bearer(otherToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(new UpdateDayRequest("Hijacked day", null))))
            .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/workout-days/" + firstDayId)
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(new UpdateDayRequest("Upper body", "Updated notes"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.days[0].name").value("Upper body"));

        for (int i = 0; i < 2; i++) {
            AddWorkoutExerciseRequest add = new AddWorkoutExerciseRequest(
                variations.get(i), 90, "Exercise " + i,
                List.of(new PrescriptionInput(1, 8, 12, new BigDecimal("30.00"), 90,
                    null, null, new BigDecimal("7.0"), null)));
            mockMvc.perform(post("/api/v1/workout-days/" + firstDayId + "/exercises")
                    .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(jsonMapper.writeValueAsString(add)))
                .andExpect(status().isCreated());
        }

        var beforeOrder = jdbc.query("""
            SELECT BIN_TO_UUID(id) FROM exercicios_treino
            WHERE dia_treino_id=UUID_TO_BIN(?) ORDER BY ordem
            """, (rs, row) -> UUID.fromString(rs.getString(1)), firstDayId.toString());
        assertEquals(2, beforeOrder.size());

        ReorderItemsRequest reverseDays = new ReorderItemsRequest(List.of(secondDayId, firstDayId));
        mockMvc.perform(put("/api/v1/workouts/" + workoutId + "/days/order")
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(reverseDays)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.days[0].id").value(secondDayId.toString()));

        UUID firstExercise = beforeOrder.get(0);
        UUID secondExercise = beforeOrder.get(1);
        UpdateWorkoutExerciseRequest updateExercise = new UpdateWorkoutExerciseRequest(
            variations.get(1), 120, "Updated by HTTP",
            List.of(
                new PrescriptionInput(1, 6, 8, new BigDecimal("42.50"), 120,
                    null, null, new BigDecimal("8.0"), "Top set"),
                new PrescriptionInput(2, 8, 10, new BigDecimal("35.00"), 90,
                    null, null, new BigDecimal("7.0"), "Back-off")
            )
        );
        mockMvc.perform(put("/api/v1/workout-exercises/" + secondExercise)
                .header(HttpHeaders.AUTHORIZATION, bearer(otherToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(updateExercise)))
            .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/workout-exercises/" + secondExercise)
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(updateExercise)))
            .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/workout-days/" + firstDayId + "/exercises/order")
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(
                    new ReorderItemsRequest(List.of(secondExercise, firstExercise)))))
            .andExpect(status().isOk());

        mockMvc.perform(put("/api/v1/workouts/" + workoutId + "/days/order")
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(
                    new ReorderItemsRequest(List.of(firstDayId)))))
            .andExpect(status().isBadRequest())
            .andExpect(jsonPath("$.code").value("INVALID_DAY_ORDER"));

        CreateFoodRequest createFood = foodRequest("HTTP editable food " + suffix, "120");
        MvcResult foodResult = mockMvc.perform(post("/api/v1/nutrition/foods")
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(createFood)))
            .andExpect(status().isCreated())
            .andReturn();
        var foodTree = jsonMapper.readTree(foodResult.getResponse().getContentAsString());
        UUID foodId = UUID.fromString(foodTree.get("id").asString());
        UUID portionId = UUID.fromString(foodTree.get("portions").get(0).get("id").asString());

        CreateMealRequest createMeal = mealRequest(
            "Lunch", "ALMOCO", Instant.parse("2026-12-23T15:00:00Z"),
            "Initial notes", foodId, portionId, "100");
        MvcResult mealResult = mockMvc.perform(post("/api/v1/nutrition/meals")
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(createMeal)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID mealId = UUID.fromString(jsonMapper.readTree(mealResult.getResponse().getContentAsString())
            .get("id").asString());

        CreateMealRequest updateMeal = mealRequest(
            "Edited lunch", "LANCHE_TARDE", Instant.parse("2026-12-23T16:00:00Z"),
            "Updated notes", foodId, portionId, "200");
        mockMvc.perform(put("/api/v1/nutrition/meals/" + mealId)
                .header(HttpHeaders.AUTHORIZATION, bearer(otherToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(updateMeal)))
            .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/nutrition/meals/" + mealId)
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(updateMeal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.name").value("Edited lunch"))
            .andExpect(jsonPath("$.notes").value("Updated notes"))
            .andExpect(jsonPath("$.items[0].foodName").value("HTTP editable food " + suffix));

        LocalDate start = LocalDate.of(2026, 12, 23);
        GoalRequest firstGoal = goalRequest("2000", start, LocalDate.of(2026, 12, 31));
        MvcResult goalResult = mockMvc.perform(post("/api/v1/nutrition/goals")
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(firstGoal)))
            .andExpect(status().isCreated())
            .andReturn();
        UUID goalId = UUID.fromString(jsonMapper.readTree(goalResult.getResponse().getContentAsString())
            .get("id").asString());

        GoalRequest updatedGoal = new GoalRequest(new BigDecimal("2100"), new BigDecimal("140"),
            new BigDecimal("220"), new BigDecimal("70"), new BigDecimal("25"),
            start, LocalDate.of(2026, 12, 31), "USUARIO", "Updated target");
        mockMvc.perform(put("/api/v1/nutrition/goals/" + goalId)
                .header(HttpHeaders.AUTHORIZATION, bearer(otherToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(updatedGoal)))
            .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/nutrition/goals/" + goalId)
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(updatedGoal)))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.notes").value("Updated target"));

        mockMvc.perform(patch("/api/v1/nutrition/goals/" + goalId + "/end")
                .header(HttpHeaders.AUTHORIZATION, bearer(ownerToken))
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(
                    new GoalEndRequest(LocalDate.of(2026, 12, 25)))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.endsOn").value("2026-12-25"));
    }

    private String register(String email, String ip) throws Exception {
        mockMvc.perform(post("/api/v1/auth/register")
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of(
                    "nomeCompleto", "Workout Nutrition Editing User",
                    "email", email,
                    "senha", "StrongPassword123!"
                ))))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.emailVerificationRequired").value(true));

        String token = latestVerificationToken();
        mockMvc.perform(post("/api/v1/auth/email/verification/confirm")
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of("token", token))))
            .andExpect(status().isNoContent());

        entityManager.clear();

        MvcResult login = mockMvc.perform(post("/api/v1/auth/login")
                .with(request -> {
                    request.setRemoteAddr(ip);
                    return request;
                })
                .contentType(MediaType.APPLICATION_JSON)
                .content(jsonMapper.writeValueAsString(Map.of(
                    "email", email,
                    "senha", "StrongPassword123!"
                ))))
            .andExpect(status().isOk())
            .andReturn();
        return jsonMapper.readTree(login.getResponse().getContentAsString())
            .get("accessToken").asString();
    }

    private String latestVerificationToken() {
        ArgumentCaptor<SimpleMailMessage> captor = ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender, atLeastOnce()).send(captor.capture());
        var messages = captor.getAllValues();
        String body = messages.get(messages.size() - 1).getText();
        Matcher matcher = Pattern.compile("[?&]token=([A-Za-z0-9_-]{43})").matcher(body);
        if (!matcher.find()) {
            throw new AssertionError("Verification email did not contain a 256-bit token.");
        }
        return matcher.group(1);
    }

    private UUID firstDayId(MvcResult result) throws Exception {
        return dayIdAt(result, 0);
    }

    private UUID dayIdAt(MvcResult result, int index) throws Exception {
        return UUID.fromString(jsonMapper.readTree(result.getResponse().getContentAsString())
            .get("days").get(index).get("id").asString());
    }

    private CreateFoodRequest foodRequest(String name, String calories) {
        return new CreateFoodRequest(name, null, "CEREAIS", "COZIDO", "G", null,
            List.of(
                new NutrientInput("ENERGY_KCAL", new BigDecimal(calories)),
                new NutrientInput("PROTEIN_G", new BigDecimal("10")),
                new NutrientInput("CARBOHYDRATE_G", new BigDecimal("20")),
                new NutrientInput("TOTAL_FAT_G", new BigDecimal("5")),
                new NutrientInput("FIBER_G", new BigDecimal("2")),
                new NutrientInput("SODIUM_MG", new BigDecimal("10"))
            ),
            List.of(new PortionInput("100 g", new BigDecimal("100"), "G",
                new BigDecimal("100"), null, true)));
    }

    private CreateMealRequest mealRequest(
            String name, String type, Instant consumedAt, String notes,
            UUID foodId, UUID portionId, String quantity) {
        return new CreateMealRequest(name, type, consumedAt, notes,
            List.of(new MealItemInput(foodId, portionId, new BigDecimal(quantity), null)));
    }

    private GoalRequest goalRequest(String calories, LocalDate startsOn, LocalDate endsOn) {
        return new GoalRequest(new BigDecimal(calories), new BigDecimal("140"),
            new BigDecimal("220"), new BigDecimal("70"), new BigDecimal("25"),
            startsOn, endsOn, "USUARIO", null);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }
}
