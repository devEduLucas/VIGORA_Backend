package com.fitness.fitness_api.nutrition.repository;
import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import com.fitness.fitness_api.nutrition.service.NutritionCalculator.Calculated;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Repository
public class MealRepository {
 private final NamedParameterJdbcTemplate jdbc;
 public MealRepository(NamedParameterJdbcTemplate jdbc){this.jdbc=jdbc;}
 @Transactional public UUID create(UUID u,CreateMealRequest r,String zone,List<PreparedItem> items){
  UUID id=UUID.randomUUID();
  jdbc.update("INSERT INTO refeicoes(id,usuario_id,nome,tipo,consumida_em,fuso_horario_snapshot,observacoes) VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:u),:name,:type,:date,:zone,:notes)",
   new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()).addValue("name",r.name().trim()).addValue("type",r.type())
    .addValue("date",Timestamp.from(r.consumedAt())).addValue("zone",zone).addValue("notes",r.notes()));
  for(PreparedItem item:items){Calculated c=item.calculated();
   jdbc.update("""
    INSERT INTO itens_refeicao(id,refeicao_id,alimento_id,nome_alimento_snapshot,marca_snapshot,quantidade_informada,
    unidade_informada,gramas_consumidas,mililitros_consumidos,calorias_kcal_snapshot,proteinas_g_snapshot,
    carboidratos_g_snapshot,gorduras_g_snapshot,fibras_g_snapshot,sodio_mg_snapshot,outros_nutrientes_snapshot,
    fonte_nome_snapshot,fonte_versao_snapshot,referencia_nutricional_snapshot)
    VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:meal),UUID_TO_BIN(:food),:foodName,:brand,:quantity,:unit,:grams,:ml,
    :calories,:protein,:carbs,:fat,:fiber,:sodium,CAST(:other AS JSON),:source,:version,:reference)
    """,new MapSqlParameterSource().addValue("id",UUID.randomUUID().toString()).addValue("meal",id.toString())
    .addValue("food",item.food().id().toString()).addValue("foodName",item.food().name()).addValue("brand",item.food().brand())
    .addValue("quantity",item.quantity()).addValue("unit",c.unit()).addValue("grams",c.grams()).addValue("ml",c.milliliters())
    .addValue("calories",c.calories()).addValue("protein",c.protein()).addValue("carbs",c.carbs()).addValue("fat",c.fat())
    .addValue("fiber",c.fiber()).addValue("sodium",c.sodium()).addValue("other",c.otherNutrients())
    .addValue("source",item.food().sourceName()).addValue("version",item.food().sourceVersion()).addValue("reference",item.food().attribution()));
  }
  return id;
 }
 public Optional<MealDetail> find(UUID u,UUID id){
  var rows=jdbc.query("""
   SELECT BIN_TO_UUID(id) id,nome,tipo,consumida_em,fuso_horario_snapshot,observacoes
   FROM refeicoes WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u) AND excluido_em IS NULL
   """,new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()),
   (rs,n)->detail(UUID.fromString(rs.getString("id")),rs.getString("nome"),rs.getString("tipo"),rs.getTimestamp("consumida_em").toInstant(),rs.getString("fuso_horario_snapshot"),rs.getString("observacoes")));
  return rows.stream().findFirst();
 }
 private MealDetail detail(UUID id,String name,String type,Instant date,String zone,String notes){
  List<MealItem> items=jdbc.query("""
   SELECT BIN_TO_UUID(i.id) id,BIN_TO_UUID(i.alimento_id) food_id,i.nome_alimento_snapshot,i.marca_snapshot,
   i.quantidade_informada,i.unidade_informada,i.gramas_consumidas,i.mililitros_consumidos,i.calorias_kcal_snapshot,
   i.proteinas_g_snapshot,i.carboidratos_g_snapshot,i.gorduras_g_snapshot,i.fibras_g_snapshot,i.sodio_mg_snapshot,
   i.outros_nutrientes_snapshot,i.fonte_nome_snapshot,i.fonte_versao_snapshot
   FROM itens_refeicao i WHERE i.refeicao_id=UUID_TO_BIN(:id) ORDER BY i.criado_em
   """,Map.of("id",id.toString()),(rs,n)->new MealItem(UUID.fromString(rs.getString("id")),uuidOrNull(rs.getString("food_id")),
    rs.getString("nome_alimento_snapshot"),rs.getString("marca_snapshot"),rs.getBigDecimal("quantidade_informada"),
    rs.getString("unidade_informada"),rs.getBigDecimal("gramas_consumidas"),rs.getBigDecimal("mililitros_consumidos"),
    rs.getBigDecimal("calorias_kcal_snapshot"),rs.getBigDecimal("proteinas_g_snapshot"),rs.getBigDecimal("carboidratos_g_snapshot"),
    rs.getBigDecimal("gorduras_g_snapshot"),rs.getBigDecimal("fibras_g_snapshot"),rs.getBigDecimal("sodio_mg_snapshot"),
    rs.getString("outros_nutrientes_snapshot"),rs.getString("fonte_nome_snapshot"),rs.getString("fonte_versao_snapshot")));
  return new MealDetail(id,name,type,date,zone,notes,items,sum(items,0),sum(items,1),sum(items,2),sum(items,3),sum(items,4));
 }
 public Page<MealSummary> list(UUID u,int page,int size,Instant from,Instant to){
  var p=new MapSqlParameterSource().addValue("u",u.toString()).addValue("limit",size).addValue("offset",(long)page*size)
   .addValue("from",from==null?null:Timestamp.from(from)).addValue("to",to==null?null:Timestamp.from(to));
  String where=" WHERE r.usuario_id=UUID_TO_BIN(:u) AND r.excluido_em IS NULL AND (:from IS NULL OR r.consumida_em>=:from) AND (:to IS NULL OR r.consumida_em<:to)";
  long total=jdbc.queryForObject("SELECT COUNT(*) FROM refeicoes r"+where,p,Long.class);
  var rows=jdbc.query("""
   SELECT BIN_TO_UUID(r.id) id,r.nome,r.tipo,r.consumida_em,COUNT(i.id) item_count,COALESCE(SUM(i.calorias_kcal_snapshot),0) calories
   FROM refeicoes r LEFT JOIN itens_refeicao i ON i.refeicao_id=r.id
   """+where+" GROUP BY r.id,r.nome,r.tipo,r.consumida_em ORDER BY r.consumida_em DESC LIMIT :limit OFFSET :offset",
   p,(rs,n)->new MealSummary(UUID.fromString(rs.getString("id")),rs.getString("nome"),rs.getString("tipo"),rs.getTimestamp("consumida_em").toInstant(),rs.getInt("item_count"),rs.getBigDecimal("calories")));
  return new Page<>(rows,page,size,total,(int)Math.ceil((double)total/size));
 }
 @Transactional public boolean delete(UUID u,UUID id){return jdbc.update("UPDATE refeicoes SET excluido_em=CURRENT_TIMESTAMP(6) WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u) AND excluido_em IS NULL",
  new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()))==1;}
 public DailyTotals totals(UUID u,Instant from,Instant to){
  return jdbc.query("""
   SELECT COALESCE(SUM(i.calorias_kcal_snapshot),0) calories,COALESCE(SUM(i.proteinas_g_snapshot),0) protein,
   COALESCE(SUM(i.carboidratos_g_snapshot),0) carbs,COALESCE(SUM(i.gorduras_g_snapshot),0) fat,
   COALESCE(SUM(i.fibras_g_snapshot),0) fiber,COALESCE(SUM(i.sodio_mg_snapshot),0) sodium
   FROM refeicoes r JOIN itens_refeicao i ON i.refeicao_id=r.id
   WHERE r.usuario_id=UUID_TO_BIN(:u) AND r.excluido_em IS NULL AND r.consumida_em>=:from AND r.consumida_em<:to
   """,new MapSqlParameterSource().addValue("u",u.toString()).addValue("from",Timestamp.from(from)).addValue("to",Timestamp.from(to)),
   rs->rs.next()?new DailyTotals(rs.getBigDecimal("calories"),rs.getBigDecimal("protein"),rs.getBigDecimal("carbs"),rs.getBigDecimal("fat"),rs.getBigDecimal("fiber"),rs.getBigDecimal("sodium")):new DailyTotals(null,null,null,null,null,null));
 }
 private static java.math.BigDecimal sum(List<MealItem> items,int n){return items.stream().map(i->switch(n){case 0->i.caloriesKcal();case 1->i.proteinGrams();case 2->i.carbohydrateGrams();case 3->i.fatGrams();default->i.fiberGrams();}).reduce(java.math.BigDecimal.ZERO,java.math.BigDecimal::add);}
 private static UUID uuidOrNull(String s){return s==null?null:UUID.fromString(s);}
 public record PreparedItem(FoodDetail food,java.math.BigDecimal quantity,Calculated calculated){}
 public record DailyTotals(java.math.BigDecimal calories,java.math.BigDecimal protein,java.math.BigDecimal carbs,java.math.BigDecimal fat,java.math.BigDecimal fiber,java.math.BigDecimal sodium){}
}
