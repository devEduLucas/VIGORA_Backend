package com.fitness.fitness_api.nutrition.repository;

import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Repository
public class FoodCatalogRepository {
    private final NamedParameterJdbcTemplate jdbc;

    public FoodCatalogRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Page<FoodSummary> search(UUID user, String query, int page, int size) {
        MapSqlParameterSource parameters = new MapSqlParameterSource()
            .addValue("userId", user.toString())
            .addValue("query", query)
            .addValue("limit", size)
            .addValue("offset", (long) page * size);

        String where = """
            WHERE a.status = 'ATIVO' AND a.excluido_em IS NULL
              AND (a.proprietario_usuario_id IS NULL OR a.proprietario_usuario_id = UUID_TO_BIN(:userId))
              AND (:query = '' OR a.nome LIKE CONCAT('%', :query, '%') OR a.marca LIKE CONCAT('%', :query, '%'))
            """;
        long total = jdbc.queryForObject("SELECT COUNT(*) FROM alimentos a " + where, parameters, Long.class);

        List<FoodSummary> rows = jdbc.query("""
            SELECT BIN_TO_UUID(a.id) id, a.nome, a.marca, a.categoria, a.preparacao, a.base_medida,
                   (a.proprietario_usuario_id IS NOT NULL) custom, f.nome source_name
            FROM alimentos a
            LEFT JOIN fontes_nutricionais f ON f.id = a.fonte_nutricional_id
            """ + where + """
            ORDER BY a.nome, a.marca
            LIMIT :limit OFFSET :offset
            """, parameters, (rs, row) -> new FoodSummary(
                UUID.fromString(rs.getString("id")), rs.getString("nome"), rs.getString("marca"),
                rs.getString("categoria"), rs.getString("preparacao"), rs.getString("base_medida"),
                rs.getBoolean("custom"), rs.getString("source_name")
            ));
        return new Page<>(rows, page, size, total, (int) Math.ceil((double) total / size));
    }

    public Optional<FoodDetail> find(UUID user, UUID foodId) {
        List<FoodRow> rows = jdbc.query("""
            SELECT BIN_TO_UUID(a.id) id, a.nome, a.marca, a.categoria, a.preparacao, a.base_medida,
                   a.densidade_g_ml, (a.proprietario_usuario_id IS NOT NULL) custom,
                   f.nome source_name, f.versao_base, f.atribuicao
            FROM alimentos a
            LEFT JOIN fontes_nutricionais f ON f.id = a.fonte_nutricional_id
            WHERE a.id = UUID_TO_BIN(:foodId) AND a.status = 'ATIVO' AND a.excluido_em IS NULL
              AND (a.proprietario_usuario_id IS NULL OR a.proprietario_usuario_id = UUID_TO_BIN(:userId))
            """, new MapSqlParameterSource().addValue("foodId", foodId.toString()).addValue("userId", user.toString()),
            (rs, row) -> new FoodRow(
                UUID.fromString(rs.getString("id")), rs.getString("nome"), rs.getString("marca"),
                rs.getString("categoria"), rs.getString("preparacao"), rs.getString("base_medida"),
                rs.getBigDecimal("densidade_g_ml"), rs.getBoolean("custom"), rs.getString("source_name"),
                rs.getString("versao_base"), rs.getString("atribuicao")
            ));

        if (rows.isEmpty()) {
            return Optional.empty();
        }

        FoodRow food = rows.get(0);
        List<NutrientValue> nutrientValues = nutrients(foodId);
        Set<String> present = new HashSet<>();
        nutrientValues.forEach(nutrient -> present.add(nutrient.code()));
        List<String> missing = allNutrientCodes().stream().filter(code -> !present.contains(code)).toList();

        return Optional.of(new FoodDetail(
            food.id(), food.name(), food.brand(), food.category(), food.preparation(), food.baseMeasure(),
            food.density(), food.custom(), food.sourceName(), food.sourceVersion(), food.attribution(),
            nutrientValues, portions(foodId), missing
        ));
    }

    private List<NutrientValue> nutrients(UUID foodId) {
        return jdbc.query("""
            SELECT n.codigo, n.nome, n.unidade, an.quantidade_por_100
            FROM alimento_nutrientes an
            JOIN nutrientes n ON n.id = an.nutriente_id
            WHERE an.alimento_id = UUID_TO_BIN(:foodId)
            ORDER BY n.codigo
            """, Map.of("foodId", foodId.toString()), (rs, row) -> new NutrientValue(
                rs.getString("codigo"), rs.getString("nome"), rs.getString("unidade"),
                rs.getBigDecimal("quantidade_por_100")
            ));
    }

    private List<String> allNutrientCodes() {
        return jdbc.query("SELECT codigo FROM nutrientes ORDER BY codigo", Map.of(),
            (rs, row) -> rs.getString("codigo"));
    }

    private List<FoodPortion> portions(UUID foodId) {
        return jdbc.query("""
            SELECT BIN_TO_UUID(id) id, nome, quantidade_referencia, unidade_referencia,
                   equivalente_gramas, equivalente_ml, padrao
            FROM porcoes_alimentos
            WHERE alimento_id = UUID_TO_BIN(:foodId)
            ORDER BY padrao DESC, nome
            """, Map.of("foodId", foodId.toString()), (rs, row) -> new FoodPortion(
                UUID.fromString(rs.getString("id")), rs.getString("nome"), rs.getBigDecimal("quantidade_referencia"),
                rs.getString("unidade_referencia"), rs.getBigDecimal("equivalente_gramas"),
                rs.getBigDecimal("equivalente_ml"), rs.getBoolean("padrao")
            ));
    }

    @Transactional
    public UUID createPrivate(UUID user, CreateFoodRequest request) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
            INSERT INTO alimentos(id, proprietario_usuario_id, fonte_nutricional_id, nome, marca, categoria,
                                  preparacao, base_medida, densidade_g_ml, status)
            VALUES(UUID_TO_BIN(:id), UUID_TO_BIN(:userId), NULL, :name, :brand, :category,
                   :preparation, :baseMeasure, :density, 'ATIVO')
            """, new MapSqlParameterSource().addValue("id", id.toString()).addValue("userId", user.toString())
            .addValue("name", request.name().trim()).addValue("brand", request.brand())
            .addValue("category", request.category()).addValue("preparation", request.preparation())
            .addValue("baseMeasure", request.baseMeasure()).addValue("density", request.densityGramsPerMl()));

        for (NutrientInput nutrient : request.nutrients()) {
            UUID nutrientId = nutrientId(nutrient.code());
            if (nutrientId == null) {
                throw new IllegalArgumentException("Código de nutriente não cadastrado: " + nutrient.code());
            }
            jdbc.update("""
                INSERT INTO alimento_nutrientes(alimento_id, nutriente_id, quantidade_por_100)
                VALUES(UUID_TO_BIN(:foodId), UUID_TO_BIN(:nutrientId), :quantity)
                """, new MapSqlParameterSource().addValue("foodId", id.toString())
                .addValue("nutrientId", nutrientId.toString()).addValue("quantity", nutrient.quantityPer100()));
        }

        if (request.portions() != null) {
            for (PortionInput portion : request.portions()) {
                jdbc.update("""
                    INSERT INTO porcoes_alimentos(id, alimento_id, nome, quantidade_referencia, unidade_referencia,
                                                  equivalente_gramas, equivalente_ml, padrao)
                    VALUES(UUID_TO_BIN(:id), UUID_TO_BIN(:foodId), :name, :quantity, :unit, :grams, :milliliters, :standard)
                    """, new MapSqlParameterSource().addValue("id", UUID.randomUUID().toString())
                    .addValue("foodId", id.toString()).addValue("name", portion.name().trim())
                    .addValue("quantity", portion.referenceQuantity()).addValue("unit", portion.referenceUnit())
                    .addValue("grams", portion.equivalentGrams()).addValue("milliliters", portion.equivalentMl())
                    .addValue("standard", portion.standard()));
            }
        }
        return id;
    }


    @Transactional
    public boolean updatePrivate(UUID user, UUID foodId, CreateFoodRequest request) {
        List<Integer> owned = jdbc.query("""
            SELECT 1 FROM alimentos
            WHERE id=UUID_TO_BIN(:foodId)
              AND proprietario_usuario_id=UUID_TO_BIN(:userId)
              AND status='ATIVO' AND excluido_em IS NULL
            FOR UPDATE
            """, new MapSqlParameterSource()
            .addValue("foodId", foodId.toString())
            .addValue("userId", user.toString()), (rs, row) -> rs.getInt(1));
        if (owned.isEmpty()) {
            return false;
        }

        FoodDetail current = find(user, foodId).orElseThrow();
        if (sameFood(current, request)) {
            return true;
        }

        jdbc.update("""
            UPDATE alimentos
            SET nome = :name, marca = :brand, categoria = :category, preparacao = :preparation,
                base_medida = :baseMeasure, densidade_g_ml = :density, atualizado_em = UTC_TIMESTAMP(6)
            WHERE id = UUID_TO_BIN(:foodId)
              AND proprietario_usuario_id = UUID_TO_BIN(:userId)
              AND status = 'ATIVO' AND excluido_em IS NULL
            """, new MapSqlParameterSource().addValue("foodId", foodId.toString())
            .addValue("userId", user.toString()).addValue("name", request.name().trim())
            .addValue("brand", request.brand()).addValue("category", request.category())
            .addValue("preparation", request.preparation()).addValue("baseMeasure", request.baseMeasure())
            .addValue("density", request.densityGramsPerMl()));

        // Historical meal items retain their own immutable nutrient snapshots.
        jdbc.update("DELETE FROM alimento_nutrientes WHERE alimento_id = UUID_TO_BIN(:id)",
            Map.of("id", foodId.toString()));
        jdbc.update("DELETE FROM porcoes_alimentos WHERE alimento_id = UUID_TO_BIN(:id)",
            Map.of("id", foodId.toString()));

        for (NutrientInput nutrient : request.nutrients()) {
            UUID nutrientId = nutrientId(nutrient.code());
            if (nutrientId == null) {
                throw new IllegalArgumentException("Código de nutriente não cadastrado: " + nutrient.code());
            }
            jdbc.update("""
                INSERT INTO alimento_nutrientes(alimento_id, nutriente_id, quantidade_por_100)
                VALUES(UUID_TO_BIN(:foodId), UUID_TO_BIN(:nutrientId), :quantity)
                """, new MapSqlParameterSource().addValue("foodId", foodId.toString())
                .addValue("nutrientId", nutrientId.toString()).addValue("quantity", nutrient.quantityPer100()));
        }

        if (request.portions() != null) {
            for (PortionInput portion : request.portions()) {
                jdbc.update("""
                    INSERT INTO porcoes_alimentos(id, alimento_id, nome, quantidade_referencia, unidade_referencia,
                                                  equivalente_gramas, equivalente_ml, padrao)
                    VALUES(UUID_TO_BIN(:id), UUID_TO_BIN(:foodId), :name, :quantity, :unit, :grams, :milliliters, :standard)
                    """, new MapSqlParameterSource().addValue("id", UUID.randomUUID().toString())
                    .addValue("foodId", foodId.toString()).addValue("name", portion.name().trim())
                    .addValue("quantity", portion.referenceQuantity()).addValue("unit", portion.referenceUnit())
                    .addValue("grams", portion.equivalentGrams()).addValue("milliliters", portion.equivalentMl())
                    .addValue("standard", portion.standard()));
            }
        }
        return true;
    }

    private boolean sameFood(FoodDetail current, CreateFoodRequest request) {
        if (!Objects.equals(current.name(), request.name().trim())
                || !Objects.equals(current.brand(), request.brand())
                || !Objects.equals(current.category(), request.category())
                || !Objects.equals(current.preparation(), request.preparation())
                || !Objects.equals(current.baseMeasure(), request.baseMeasure())
                || !sameDecimal(current.densityGramsPerMl(), request.densityGramsPerMl())) {
            return false;
        }

        List<NutrientInput> nutrients = request.nutrients().stream()
            .sorted(Comparator.comparing(NutrientInput::code))
            .toList();
        if (current.nutrients().size() != nutrients.size()) {
            return false;
        }
        for (int index = 0; index < nutrients.size(); index++) {
            NutrientValue stored = current.nutrients().get(index);
            NutrientInput requested = nutrients.get(index);
            if (!Objects.equals(stored.code(), requested.code())
                    || !sameDecimal(stored.quantityPer100(), requested.quantityPer100())) {
                return false;
            }
        }

        List<PortionInput> requestedPortions = request.portions() == null
            ? List.of()
            : request.portions();
        if (current.portions().size() != requestedPortions.size()) {
            return false;
        }
        List<FoodPortion> remainingPortions = new ArrayList<>(current.portions());
        for (PortionInput requested : requestedPortions) {
            int match = -1;
            for (int index = 0; index < remainingPortions.size(); index++) {
                if (samePortion(remainingPortions.get(index), requested)) {
                    match = index;
                    break;
                }
            }
            if (match < 0) {
                return false;
            }
            remainingPortions.remove(match);
        }
        return remainingPortions.isEmpty();
    }

    private boolean samePortion(FoodPortion stored, PortionInput requested) {
        return Objects.equals(stored.name(), requested.name().trim())
            && sameDecimal(stored.referenceQuantity(), requested.referenceQuantity())
            && Objects.equals(stored.referenceUnit(), requested.referenceUnit())
            && sameDecimal(stored.equivalentGrams(), requested.equivalentGrams())
            && sameDecimal(stored.equivalentMl(), requested.equivalentMl())
            && stored.standard() == requested.standard();
    }

    private static boolean sameDecimal(java.math.BigDecimal left, java.math.BigDecimal right) {
        return left == right || (left != null && right != null && left.compareTo(right) == 0);
    }

    @Transactional
    public boolean softDeletePrivate(UUID user, UUID foodId) {
        return jdbc.update("""
            UPDATE alimentos
            SET status = 'INATIVO', excluido_em = UTC_TIMESTAMP(6), atualizado_em = UTC_TIMESTAMP(6)
            WHERE id = UUID_TO_BIN(:foodId)
              AND proprietario_usuario_id = UUID_TO_BIN(:userId)
              AND status = 'ATIVO' AND excluido_em IS NULL
            """, new MapSqlParameterSource().addValue("foodId", foodId.toString())
            .addValue("userId", user.toString())) == 1;
    }

    private UUID nutrientId(String code) {
        List<UUID> ids = jdbc.query("SELECT BIN_TO_UUID(id) FROM nutrientes WHERE codigo = :code",
            Map.of("code", code), (rs, row) -> UUID.fromString(rs.getString(1)));
        return ids.stream().findFirst().orElse(null);
    }

    public Optional<FoodPortion> findPortion(UUID foodId, UUID portionId) {
        return portions(foodId).stream().filter(portion -> portion.id().equals(portionId)).findFirst();
    }

    public String userTimeZone(UUID user) {
        return jdbc.queryForObject("SELECT fuso_horario FROM usuarios WHERE id = UUID_TO_BIN(:userId)",
            Map.of("userId", user.toString()), String.class);
    }

    private record FoodRow(UUID id, String name, String brand, String category, String preparation,
                           String baseMeasure, java.math.BigDecimal density, boolean custom,
                           String sourceName, String sourceVersion, String attribution) {}
}
