package com.fitness.fitness_api.nutrition.repository;

import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import com.fitness.fitness_api.nutrition.exception.GoalOwnerNotFoundException;
import com.fitness.fitness_api.nutrition.exception.GoalPeriodOverlapException;
import com.fitness.fitness_api.nutrition.exception.InvalidGoalPeriodException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Repository
public class NutritionGoalRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public NutritionGoalRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public UUID create(UUID userId, GoalRequest request) {
        lockUser(userId);
        if (hasOverlap(userId, null, request.startsOn(), request.endsOn())) {
            throw new GoalPeriodOverlapException(
                "Já existe uma meta nutricional com período de vigência sobreposto.");
        }

        UUID id = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO metas_nutricionais(
                id, usuario_id, calorias_kcal, proteinas_g, carboidratos_g, gorduras_g,
                fibras_g, origem, vigencia_inicio, vigencia_fim, observacoes
            )
            VALUES(
                UUID_TO_BIN(:id), UUID_TO_BIN(:userId), :calories, :protein, :carbs, :fat,
                :fiber, :source, :startsOn, :endsOn, :notes
            )
            """, goalParameters(userId, request)
            .addValue("id", id.toString()));
        return id;
    }

    @Transactional
    public boolean update(UUID userId, UUID goalId, GoalRequest request) {
        lockUser(userId);
        if (!owns(userId, goalId)) {
            return false;
        }
        if (hasOverlap(userId, goalId, request.startsOn(), request.endsOn())) {
            throw new GoalPeriodOverlapException(
                "A atualização sobrepõe o período de vigência de outra meta nutricional.");
        }

        jdbc.update("""
            UPDATE metas_nutricionais
            SET calorias_kcal=:calories,
                proteinas_g=:protein,
                carboidratos_g=:carbs,
                gorduras_g=:fat,
                fibras_g=:fiber,
                origem=:source,
                vigencia_inicio=:startsOn,
                vigencia_fim=:endsOn,
                observacoes=:notes
            WHERE id=UUID_TO_BIN(:goalId)
              AND usuario_id=UUID_TO_BIN(:userId)
            """, goalParameters(userId, request)
            .addValue("goalId", goalId.toString()));
        return true;
    }

    @Transactional
    public boolean close(UUID userId, UUID goalId, java.time.LocalDate endsOn) {
        lockUser(userId);
        Optional<Goal> current = find(userId, goalId);
        if (current.isEmpty()) {
            return false;
        }

        Goal goal = current.orElseThrow();
        if (endsOn.isBefore(goal.startsOn())) {
            throw new InvalidGoalPeriodException(
                "A data de encerramento não pode anteceder o início da meta.");
        }
        if (hasOverlap(userId, goalId, goal.startsOn(), endsOn)) {
            throw new GoalPeriodOverlapException(
                "O encerramento solicitado sobrepõe o período de outra meta nutricional.");
        }

        jdbc.update("""
            UPDATE metas_nutricionais
            SET vigencia_fim=:endsOn
            WHERE id=UUID_TO_BIN(:goalId)
              AND usuario_id=UUID_TO_BIN(:userId)
            """, new MapSqlParameterSource()
            .addValue("endsOn", Date.valueOf(endsOn))
            .addValue("goalId", goalId.toString())
            .addValue("userId", userId.toString()));
        return true;
    }

    public Optional<Goal> find(UUID userId, UUID goalId) {
        List<Goal> rows = jdbc.query("""
            SELECT BIN_TO_UUID(id) id, calorias_kcal, proteinas_g, carboidratos_g, gorduras_g,
                   fibras_g, origem, vigencia_inicio, vigencia_fim, observacoes
            FROM metas_nutricionais
            WHERE id=UUID_TO_BIN(:goalId)
              AND usuario_id=UUID_TO_BIN(:userId)
            """, new MapSqlParameterSource()
            .addValue("goalId", goalId.toString())
            .addValue("userId", userId.toString()),
            (rs, row) -> mapGoal(rs));
        return rows.stream().findFirst();
    }

    public Optional<Goal> current(UUID userId, java.time.LocalDate date) {
        List<Goal> rows = jdbc.query("""
            SELECT BIN_TO_UUID(id) id, calorias_kcal, proteinas_g, carboidratos_g, gorduras_g,
                   fibras_g, origem, vigencia_inicio, vigencia_fim, observacoes
            FROM metas_nutricionais
            WHERE usuario_id=UUID_TO_BIN(:userId)
              AND vigencia_inicio<=:date
              AND (vigencia_fim IS NULL OR vigencia_fim>=:date)
            ORDER BY vigencia_inicio DESC
            LIMIT 1
            """, new MapSqlParameterSource()
            .addValue("userId", userId.toString())
            .addValue("date", Date.valueOf(date)),
            (rs, row) -> mapGoal(rs));
        return rows.stream().findFirst();
    }

    private MapSqlParameterSource goalParameters(UUID userId, GoalRequest request) {
        return new MapSqlParameterSource()
            .addValue("userId", userId.toString())
            .addValue("calories", request.caloriesKcal())
            .addValue("protein", request.proteinGrams())
            .addValue("carbs", request.carbohydrateGrams())
            .addValue("fat", request.fatGrams())
            .addValue("fiber", request.fiberGrams())
            .addValue("source", request.source() == null ? "USUARIO" : request.source())
            .addValue("startsOn", Date.valueOf(request.startsOn()))
            .addValue("endsOn", request.endsOn() == null ? null : Date.valueOf(request.endsOn()))
            .addValue("notes", request.notes());
    }

    private boolean hasOverlap(
            UUID userId, UUID excludedGoalId, java.time.LocalDate startsOn, java.time.LocalDate endsOn) {
        Integer overlaps = jdbc.queryForObject("""
            SELECT COUNT(*)
            FROM metas_nutricionais
            WHERE usuario_id=UUID_TO_BIN(:userId)
              AND (:excludedGoalId IS NULL OR id<>UUID_TO_BIN(:excludedGoalId))
              AND vigencia_inicio<=COALESCE(:endsOn,'9999-12-31')
              AND COALESCE(vigencia_fim,'9999-12-31')>=:startsOn
            """, new MapSqlParameterSource()
            .addValue("userId", userId.toString())
            .addValue("excludedGoalId", excludedGoalId == null ? null : excludedGoalId.toString())
            .addValue("startsOn", Date.valueOf(startsOn))
            .addValue("endsOn", endsOn == null ? null : Date.valueOf(endsOn)), Integer.class);
        return overlaps != null && overlaps > 0;
    }

    private void lockUser(UUID userId) {
        List<Integer> users = jdbc.query("""
            SELECT 1 FROM usuarios WHERE id=UUID_TO_BIN(:userId) FOR UPDATE
            """, Map.of("userId", userId.toString()), (rs, row) -> rs.getInt(1));
        if (users.isEmpty()) {
            throw new GoalOwnerNotFoundException("Usuário não encontrado.");
        }
    }

    private boolean owns(UUID userId, UUID goalId) {
        return !jdbc.query("""
            SELECT 1 FROM metas_nutricionais
            WHERE id=UUID_TO_BIN(:goalId) AND usuario_id=UUID_TO_BIN(:userId)
            """, new MapSqlParameterSource()
            .addValue("goalId", goalId.toString())
            .addValue("userId", userId.toString()), (rs, row) -> rs.getInt(1)).isEmpty();
    }

    private static Goal mapGoal(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Goal(
            UUID.fromString(rs.getString("id")),
            rs.getBigDecimal("calorias_kcal"),
            rs.getBigDecimal("proteinas_g"),
            rs.getBigDecimal("carboidratos_g"),
            rs.getBigDecimal("gorduras_g"),
            rs.getBigDecimal("fibras_g"),
            rs.getString("origem"),
            rs.getDate("vigencia_inicio").toLocalDate(),
            rs.getDate("vigencia_fim") == null ? null : rs.getDate("vigencia_fim").toLocalDate(),
            rs.getString("observacoes")
        );
    }
}
