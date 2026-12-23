package com.fitness.fitness_api.nutrition.repository;

import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import com.fitness.fitness_api.nutrition.service.NutritionCalculator.Calculated;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Repository
public class MealRepository {

    private final NamedParameterJdbcTemplate jdbc;
    private final JsonMapper jsonMapper;

    public MealRepository(NamedParameterJdbcTemplate jdbc, JsonMapper jsonMapper) {
        this.jdbc = jdbc;
        this.jsonMapper = jsonMapper;
    }

    @Transactional
    public UUID create(UUID userId, CreateMealRequest request, String timeZone, List<PreparedItem> items) {
        UUID mealId = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO refeicoes(id, usuario_id, nome, tipo, consumida_em, fuso_horario_snapshot, observacoes)
            VALUES(UUID_TO_BIN(:id), UUID_TO_BIN(:userId), :name, :type, :consumedAt, :timeZone, :notes)
            """, new MapSqlParameterSource()
            .addValue("id", mealId.toString())
            .addValue("userId", userId.toString())
            .addValue("name", request.name().trim())
            .addValue("type", request.type())
            .addValue("consumedAt", Timestamp.from(request.consumedAt()))
            .addValue("timeZone", timeZone)
            .addValue("notes", request.notes()));

        insertItems(mealId, items);
        return mealId;
    }

    @Transactional
    public boolean update(UUID userId, UUID mealId, CreateMealRequest request, List<PreparedItem> items) {
        List<Integer> ownedMeals = jdbc.query("""
            SELECT 1 FROM refeicoes
            WHERE id=UUID_TO_BIN(:mealId)
              AND usuario_id=UUID_TO_BIN(:userId)
              AND excluido_em IS NULL
            FOR UPDATE
            """, new MapSqlParameterSource()
            .addValue("mealId", mealId.toString())
            .addValue("userId", userId.toString()), (rs, row) -> rs.getInt(1));

        if (ownedMeals.isEmpty()) {
            return false;
        }

        MealDetail existing = find(userId, mealId).orElseThrow();
        if (Objects.equals(existing.name(), request.name().trim())
                && Objects.equals(existing.type(), request.type())
                && Objects.equals(existing.consumedAt(), request.consumedAt())
                && Objects.equals(existing.notes(), request.notes())
                && sameItems(existing.items(), items)) {
            return true;
        }

        jdbc.update("""
            UPDATE refeicoes
            SET nome=:name, tipo=:type, consumida_em=:consumedAt, observacoes=:notes
            WHERE id=UUID_TO_BIN(:mealId)
              AND usuario_id=UUID_TO_BIN(:userId)
              AND excluido_em IS NULL
            """, new MapSqlParameterSource()
            .addValue("name", request.name().trim())
            .addValue("type", request.type())
            .addValue("consumedAt", Timestamp.from(request.consumedAt()))
            .addValue("notes", request.notes())
            .addValue("mealId", mealId.toString())
            .addValue("userId", userId.toString()));

        // The meal is explicitly being edited; its item snapshots are replaced atomically.
        // The original time-zone snapshot remains unchanged to preserve its recording context.
        jdbc.update("DELETE FROM itens_refeicao WHERE refeicao_id=UUID_TO_BIN(:mealId)",
            Map.of("mealId", mealId.toString()));
        insertItems(mealId, items);
        return true;
    }

    private boolean sameItems(List<MealItem> existing, List<PreparedItem> requested) {
        if (existing.size() != requested.size()) {
            return false;
        }

        List<MealItem> remaining = new ArrayList<>(existing);
        for (PreparedItem candidate : requested) {
            int match = -1;
            for (int index = 0; index < remaining.size(); index++) {
                if (sameItem(remaining.get(index), candidate)) {
                    match = index;
                    break;
                }
            }
            if (match < 0) {
                return false;
            }
            remaining.remove(match);
        }
        return remaining.isEmpty();
    }

    private boolean sameItem(MealItem stored, PreparedItem candidate) {
        Calculated calculated = candidate.calculated();
        FoodDetail food = candidate.food();
        return Objects.equals(stored.foodId(), food.id())
            && Objects.equals(stored.foodName(), food.name())
            && Objects.equals(stored.brand(), food.brand())
            && sameDecimal(stored.quantity(), candidate.quantity())
            && Objects.equals(stored.unit(), calculated.unit())
            && sameDecimal(stored.grams(), calculated.grams())
            && sameDecimal(stored.milliliters(), calculated.milliliters())
            && sameDecimal(stored.caloriesKcal(), calculated.calories())
            && sameDecimal(stored.proteinGrams(), calculated.protein())
            && sameDecimal(stored.carbohydrateGrams(), calculated.carbs())
            && sameDecimal(stored.fatGrams(), calculated.fat())
            && sameDecimal(stored.fiberGrams(), calculated.fiber())
            && sameDecimal(stored.sodiumMg(), calculated.sodium())
            && jsonEquals(stored.otherNutrients(), calculated.otherNutrients())
            && new HashSet<>(stored.missingNutrients()).equals(
                new HashSet<>(parseMissingNutrients(calculated.missingNutrientsJson())))
            && Objects.equals(stored.sourceName(), food.sourceName())
            && Objects.equals(stored.sourceVersion(), food.sourceVersion());
    }

    private boolean jsonEquals(String left, String right) {
        if (left == null || right == null) {
            return Objects.equals(left, right);
        }
        try {
            return jsonMapper.readTree(left).equals(jsonMapper.readTree(right));
        } catch (Exception exception) {
            return false;
        }
    }

    private static boolean sameDecimal(BigDecimal left, BigDecimal right) {
        return left == right || (left != null && right != null && left.compareTo(right) == 0);
    }

    private void insertItems(UUID mealId, List<PreparedItem> items) {
        for (PreparedItem item : items) {
            Calculated calculated = item.calculated();
            jdbc.update("""
                INSERT INTO itens_refeicao(
                    id, refeicao_id, alimento_id, nome_alimento_snapshot, marca_snapshot, quantidade_informada,
                    unidade_informada, gramas_consumidas, mililitros_consumidos, calorias_kcal_snapshot,
                    proteinas_g_snapshot, carboidratos_g_snapshot, gorduras_g_snapshot, fibras_g_snapshot,
                    sodio_mg_snapshot, outros_nutrientes_snapshot, nutrientes_ausentes_snapshot,
                    fonte_nome_snapshot, fonte_versao_snapshot, referencia_nutricional_snapshot
                )
                VALUES(
                    UUID_TO_BIN(:id), UUID_TO_BIN(:mealId), UUID_TO_BIN(:foodId), :foodName, :brand, :quantity,
                    :unit, :grams, :milliliters, :calories, :protein, :carbohydrates, :fat, :fiber,
                    :sodium, CAST(:otherNutrients AS JSON), CAST(:missingNutrients AS JSON),
                    :sourceName, :sourceVersion, :reference
                )
                """, new MapSqlParameterSource()
                .addValue("id", UUID.randomUUID().toString())
                .addValue("mealId", mealId.toString())
                .addValue("foodId", item.food().id().toString())
                .addValue("foodName", item.food().name())
                .addValue("brand", item.food().brand())
                .addValue("quantity", item.quantity())
                .addValue("unit", calculated.unit())
                .addValue("grams", calculated.grams())
                .addValue("milliliters", calculated.milliliters())
                .addValue("calories", calculated.calories())
                .addValue("protein", calculated.protein())
                .addValue("carbohydrates", calculated.carbs())
                .addValue("fat", calculated.fat())
                .addValue("fiber", calculated.fiber())
                .addValue("sodium", calculated.sodium())
                .addValue("otherNutrients", calculated.otherNutrients())
                .addValue("missingNutrients", calculated.missingNutrientsJson())
                .addValue("sourceName", item.food().sourceName())
                .addValue("sourceVersion", item.food().sourceVersion())
                .addValue("reference", item.food().attribution()));
        }
    }

    public Optional<MealDetail> find(UUID userId, UUID mealId) {
        List<MealDetail> rows = jdbc.query("""
            SELECT BIN_TO_UUID(id) id, nome, tipo, consumida_em, fuso_horario_snapshot, observacoes
            FROM refeicoes
            WHERE id=UUID_TO_BIN(:mealId)
              AND usuario_id=UUID_TO_BIN(:userId)
              AND excluido_em IS NULL
            """, new MapSqlParameterSource()
            .addValue("mealId", mealId.toString())
            .addValue("userId", userId.toString()),
            (rs, row) -> detail(
                UUID.fromString(rs.getString("id")),
                rs.getString("nome"),
                rs.getString("tipo"),
                rs.getTimestamp("consumida_em").toInstant(),
                rs.getString("fuso_horario_snapshot"),
                rs.getString("observacoes")
            ));
        return rows.stream().findFirst();
    }

    private MealDetail detail(
            UUID mealId, String name, String type, Instant consumedAt, String timeZone, String notes) {
        List<MealItem> items = jdbc.query("""
            SELECT BIN_TO_UUID(i.id) id, BIN_TO_UUID(i.alimento_id) food_id, i.nome_alimento_snapshot,
                   i.marca_snapshot, i.quantidade_informada, i.unidade_informada, i.gramas_consumidas,
                   i.mililitros_consumidos, i.calorias_kcal_snapshot, i.proteinas_g_snapshot,
                   i.carboidratos_g_snapshot, i.gorduras_g_snapshot, i.fibras_g_snapshot, i.sodio_mg_snapshot,
                   i.outros_nutrientes_snapshot, i.nutrientes_ausentes_snapshot,
                   i.fonte_nome_snapshot, i.fonte_versao_snapshot
            FROM itens_refeicao i
            WHERE i.refeicao_id=UUID_TO_BIN(:mealId)
            ORDER BY i.criado_em
            """, Map.of("mealId", mealId.toString()), (rs, row) -> new MealItem(
                UUID.fromString(rs.getString("id")),
                uuidOrNull(rs.getString("food_id")),
                rs.getString("nome_alimento_snapshot"),
                rs.getString("marca_snapshot"),
                rs.getBigDecimal("quantidade_informada"),
                rs.getString("unidade_informada"),
                rs.getBigDecimal("gramas_consumidas"),
                rs.getBigDecimal("mililitros_consumidos"),
                rs.getBigDecimal("calorias_kcal_snapshot"),
                rs.getBigDecimal("proteinas_g_snapshot"),
                rs.getBigDecimal("carboidratos_g_snapshot"),
                rs.getBigDecimal("gorduras_g_snapshot"),
                rs.getBigDecimal("fibras_g_snapshot"),
                rs.getBigDecimal("sodio_mg_snapshot"),
                rs.getString("outros_nutrientes_snapshot"),
                parseMissingNutrients(rs.getString("nutrientes_ausentes_snapshot")),
                rs.getString("fonte_nome_snapshot"),
                rs.getString("fonte_versao_snapshot")
            ));

        int incompleteItems = (int) items.stream().filter(MealRepository::hasMissingNutrients).count();
        return new MealDetail(mealId, name, type, consumedAt, timeZone, notes, items,
            sum(items, 0), sum(items, 1), sum(items, 2), sum(items, 3), sum(items, 4), incompleteItems);
    }

    public Page<MealSummary> list(UUID userId, int page, int size, Instant from, Instant to) {
        MapSqlParameterSource parameters = new MapSqlParameterSource()
            .addValue("userId", userId.toString())
            .addValue("limit", size)
            .addValue("offset", (long) page * size)
            .addValue("from", from == null ? null : Timestamp.from(from))
            .addValue("to", to == null ? null : Timestamp.from(to));

        String where = """
            WHERE r.usuario_id=UUID_TO_BIN(:userId) AND r.excluido_em IS NULL
              AND (:from IS NULL OR r.consumida_em >= :from)
              AND (:to IS NULL OR r.consumida_em < :to)
            """;
        long total = jdbc.queryForObject(
            "SELECT COUNT(*) FROM refeicoes r " + where, parameters, Long.class);

        List<MealSummary> rows = jdbc.query("""
            SELECT BIN_TO_UUID(r.id) id, r.nome, r.tipo, r.consumida_em, COUNT(i.id) item_count,
                   SUM(i.calorias_kcal_snapshot) calories,
                   COUNT(CASE WHEN i.nutrientes_ausentes_snapshot IS NOT NULL
                                   AND JSON_LENGTH(i.nutrientes_ausentes_snapshot) > 0 THEN i.id END) incomplete_items
            FROM refeicoes r
            LEFT JOIN itens_refeicao i ON i.refeicao_id=r.id
            """ + where + """
            GROUP BY r.id, r.nome, r.tipo, r.consumida_em
            ORDER BY r.consumida_em DESC
            LIMIT :limit OFFSET :offset
            """, parameters, (rs, row) -> new MealSummary(
                UUID.fromString(rs.getString("id")),
                rs.getString("nome"),
                rs.getString("tipo"),
                rs.getTimestamp("consumida_em").toInstant(),
                rs.getInt("item_count"),
                rs.getBigDecimal("calories"),
                rs.getInt("incomplete_items")
            ));

        return new Page<>(rows, page, size, total, (int) Math.ceil((double) total / size));
    }

    @Transactional
    public boolean delete(UUID userId, UUID mealId) {
        return jdbc.update("""
            UPDATE refeicoes SET excluido_em=UTC_TIMESTAMP(6)
            WHERE id=UUID_TO_BIN(:mealId)
              AND usuario_id=UUID_TO_BIN(:userId)
              AND excluido_em IS NULL
            """, new MapSqlParameterSource()
            .addValue("mealId", mealId.toString())
            .addValue("userId", userId.toString())) == 1;
    }

    public DailyTotals totals(UUID userId, Instant from, Instant to) {
        return jdbc.query("""
            SELECT SUM(i.calorias_kcal_snapshot) calories, SUM(i.proteinas_g_snapshot) protein,
                   SUM(i.carboidratos_g_snapshot) carbohydrates, SUM(i.gorduras_g_snapshot) fat,
                   SUM(i.fibras_g_snapshot) fiber, SUM(i.sodio_mg_snapshot) sodium, COUNT(i.id) item_count,
                   COUNT(CASE WHEN i.nutrientes_ausentes_snapshot IS NOT NULL
                                   AND JSON_LENGTH(i.nutrientes_ausentes_snapshot) > 0 THEN i.id END) incomplete_items
            FROM refeicoes r
            JOIN itens_refeicao i ON i.refeicao_id=r.id
            WHERE r.usuario_id=UUID_TO_BIN(:userId) AND r.excluido_em IS NULL
              AND r.consumida_em >= :from AND r.consumida_em < :to
            """, new MapSqlParameterSource()
            .addValue("userId", userId.toString())
            .addValue("from", Timestamp.from(from))
            .addValue("to", Timestamp.from(to)),
            rs -> rs.next() ? new DailyTotals(
                rs.getBigDecimal("calories"), rs.getBigDecimal("protein"),
                rs.getBigDecimal("carbohydrates"), rs.getBigDecimal("fat"),
                rs.getBigDecimal("fiber"), rs.getBigDecimal("sodium"),
                rs.getInt("item_count"), rs.getInt("incomplete_items"))
                : new DailyTotals(null, null, null, null, null, null, 0, 0));
    }

    private static BigDecimal sum(List<MealItem> items, int index) {
        return items.stream().map(item -> switch (index) {
            case 0 -> item.caloriesKcal();
            case 1 -> item.proteinGrams();
            case 2 -> item.carbohydrateGrams();
            case 3 -> item.fatGrams();
            default -> item.fiberGrams();
        }).filter(Objects::nonNull).reduce(BigDecimal::add).orElse(null);
    }

    private static boolean hasMissingNutrients(MealItem item) {
        return item.missingNutrients() != null && !item.missingNutrients().isEmpty();
    }

    private static List<String> parseMissingNutrients(String json) {
        if (json == null || json.isBlank() || "[]".equals(json.trim())) {
            return List.of();
        }
        return Arrays.stream(json.substring(1, json.length() - 1).split(","))
            .map(value -> value.trim().replace("\"", ""))
            .filter(value -> !value.isBlank())
            .toList();
    }

    private static UUID uuidOrNull(String value) {
        return value == null ? null : UUID.fromString(value);
    }

    public record PreparedItem(FoodDetail food, BigDecimal quantity, Calculated calculated) {
    }

    public record DailyTotals(
        BigDecimal calories, BigDecimal protein, BigDecimal carbohydrates, BigDecimal fat,
        BigDecimal fiber, BigDecimal sodium, int itemCount, int incompleteItems
    ) {
    }
}
