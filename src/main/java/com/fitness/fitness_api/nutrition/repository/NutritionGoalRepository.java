package com.fitness.fitness_api.nutrition.repository;
import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.sql.Date;
import java.util.*;

@Repository
public class NutritionGoalRepository {
 private final NamedParameterJdbcTemplate jdbc;
 public NutritionGoalRepository(NamedParameterJdbcTemplate jdbc){this.jdbc=jdbc;}
 @Transactional public UUID create(UUID user,GoalRequest r){
  jdbc.query("SELECT id FROM usuarios WHERE id=UUID_TO_BIN(:u) FOR UPDATE",Map.of("u",user.toString()),rs->{if(!rs.next())throw new IllegalArgumentException("Usuário não encontrado.");return rs.getBytes(1);});
  int overlaps=jdbc.queryForObject("""
   SELECT COUNT(*) FROM metas_nutricionais WHERE usuario_id=UUID_TO_BIN(:u)
   AND vigencia_inicio<=COALESCE(:end,'9999-12-31') AND COALESCE(vigencia_fim,'9999-12-31')>=:start
   """,new MapSqlParameterSource().addValue("u",user.toString()).addValue("start",Date.valueOf(r.startsOn()))
    .addValue("end",r.endsOn()==null?null:Date.valueOf(r.endsOn())),Integer.class);
  if(overlaps>0)throw new IllegalStateException("Já existe uma meta nutricional com período de vigência sobreposto.");
  UUID id=UUID.randomUUID();
  jdbc.update("""
   INSERT INTO metas_nutricionais(id,usuario_id,calorias_kcal,proteinas_g,carboidratos_g,gorduras_g,fibras_g,origem,vigencia_inicio,vigencia_fim,observacoes)
   VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:u),:calories,:protein,:carbs,:fat,:fiber,:source,:start,:end,:notes)
   """,new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",user.toString()).addValue("calories",r.caloriesKcal())
    .addValue("protein",r.proteinGrams()).addValue("carbs",r.carbohydrateGrams()).addValue("fat",r.fatGrams())
    .addValue("fiber",r.fiberGrams()).addValue("source",r.source()==null?"USUARIO":r.source())
    .addValue("start",Date.valueOf(r.startsOn())).addValue("end",r.endsOn()==null?null:Date.valueOf(r.endsOn())).addValue("notes",r.notes()));
  return id;
 }
 public Optional<Goal> current(UUID u,java.time.LocalDate date){
  var rows=jdbc.query("""
   SELECT BIN_TO_UUID(id) id,calorias_kcal,proteinas_g,carboidratos_g,gorduras_g,fibras_g,origem,vigencia_inicio,vigencia_fim,observacoes
   FROM metas_nutricionais WHERE usuario_id=UUID_TO_BIN(:u) AND vigencia_inicio<=:date AND (vigencia_fim IS NULL OR vigencia_fim>=:date)
   ORDER BY vigencia_inicio DESC LIMIT 1
   """,new MapSqlParameterSource().addValue("u",u.toString()).addValue("date",Date.valueOf(date)),
   (rs,n)->new Goal(UUID.fromString(rs.getString("id")),rs.getBigDecimal("calorias_kcal"),rs.getBigDecimal("proteinas_g"),
    rs.getBigDecimal("carboidratos_g"),rs.getBigDecimal("gorduras_g"),rs.getBigDecimal("fibras_g"),rs.getString("origem"),
    rs.getDate("vigencia_inicio").toLocalDate(),rs.getDate("vigencia_fim")==null?null:rs.getDate("vigencia_fim").toLocalDate(),rs.getString("observacoes")));
  return rows.stream().findFirst();
 }
}
