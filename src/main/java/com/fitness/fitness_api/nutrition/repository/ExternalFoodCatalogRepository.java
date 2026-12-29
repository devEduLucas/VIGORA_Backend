package com.fitness.fitness_api.nutrition.repository;

import com.fitness.fitness_api.nutrition.service.UsdaFoodDataService.FdcFood;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.Map;
import java.util.UUID;

@Repository
public class ExternalFoodCatalogRepository {

    private final NamedParameterJdbcTemplate jdbc;

    public ExternalFoodCatalogRepository(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Transactional
    public UUID findOrCreateUsdaFood(FdcFood food) {
        String displayName = food.description().trim();
        String category = food.dataType() == null ? "USDA" : food.dataType();

        jdbc.update("""
            INSERT IGNORE INTO alimentos(
                id, proprietario_usuario_id, fonte_nutricional_id, identificador_externo,
                nome, marca, categoria, preparacao, base_medida, status
            )
            SELECT UUID_TO_BIN(:id), NULL, fonte.id, :externalId,
                   :name, :brand, :category, NULL, 'G', 'ATIVO'
            FROM fontes_nutricionais fonte
            WHERE fonte.codigo = 'USDA_FDC'
            """, new MapSqlParameterSource()
            .addValue("id", UUID.randomUUID().toString())
            .addValue("externalId", Long.toString(food.fdcId()))
            .addValue("name", displayName.length() > 180 ? displayName.substring(0, 180) : displayName)
            .addValue("brand", food.brandOwner())
            .addValue("category", category.length() > 80 ? category.substring(0, 80) : category));

        UUID foodId = jdbc.queryForObject("""
            SELECT BIN_TO_UUID(alimento.id)
            FROM alimentos alimento
            JOIN fontes_nutricionais fonte ON fonte.id = alimento.fonte_nutricional_id
            WHERE fonte.codigo = 'USDA_FDC'
              AND alimento.identificador_externo = :externalId
              AND alimento.status = 'ATIVO'
              AND alimento.excluido_em IS NULL
            FOR UPDATE
            """, Map.of("externalId", Long.toString(food.fdcId())), (rs, row) ->
                UUID.fromString(rs.getString(1)));

        for (Map.Entry<String, BigDecimal> nutrient : food.nutrientsPer100Grams().entrySet()) {
            if (nutrient.getValue() == null || nutrient.getValue().signum() < 0) {
                continue;
            }
            jdbc.update("""
                INSERT INTO alimento_nutrientes(alimento_id, nutriente_id, quantidade_por_100)
                SELECT UUID_TO_BIN(:foodId), n.id, :quantity
                FROM nutrientes n
                WHERE n.codigo = :code
                ON DUPLICATE KEY UPDATE quantidade_por_100 = VALUES(quantidade_por_100)
                """, new MapSqlParameterSource()
                .addValue("foodId", foodId.toString())
                .addValue("code", nutrient.getKey())
                .addValue("quantity", nutrient.getValue()));
        }
        return foodId;
    }
}
