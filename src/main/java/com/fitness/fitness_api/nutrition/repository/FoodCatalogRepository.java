package com.fitness.fitness_api.nutrition.repository;
import com.fitness.fitness_api.nutrition.dto.NutritionDtos.*;
import org.springframework.jdbc.core.namedparam.*;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Repository
public class FoodCatalogRepository {
 private final NamedParameterJdbcTemplate jdbc;
 public FoodCatalogRepository(NamedParameterJdbcTemplate jdbc){this.jdbc=jdbc;}
 public Page<FoodSummary> search(UUID user,String q,int page,int size){
  var p=new MapSqlParameterSource().addValue("u",user.toString()).addValue("q",q).addValue("limit",size).addValue("offset",(long)page*size);
  long total=jdbc.queryForObject("SELECT COUNT(*) FROM alimentos a WHERE a.status='ATIVO' AND a.excluido_em IS NULL AND (a.proprietario_usuario_id IS NULL OR a.proprietario_usuario_id=UUID_TO_BIN(:u)) AND (:q='' OR a.nome LIKE CONCAT('%',:q,'%') OR a.marca LIKE CONCAT('%',:q,'%'))",p,Long.class);
  var rows=jdbc.query("""
   SELECT BIN_TO_UUID(a.id) id,a.nome,a.marca,a.categoria,a.preparacao,a.base_medida,
   (a.proprietario_usuario_id IS NOT NULL) custom,f.nome source_name
   FROM alimentos a LEFT JOIN fontes_nutricionais f ON f.id=a.fonte_nutricional_id
   WHERE a.status='ATIVO' AND a.excluido_em IS NULL AND (a.proprietario_usuario_id IS NULL OR a.proprietario_usuario_id=UUID_TO_BIN(:u))
   AND (:q='' OR a.nome LIKE CONCAT('%',:q,'%') OR a.marca LIKE CONCAT('%',:q,'%'))
   ORDER BY a.nome,a.marca LIMIT :limit OFFSET :offset
   """,p,(rs,n)->new FoodSummary(UUID.fromString(rs.getString("id")),rs.getString("nome"),rs.getString("marca"),
    rs.getString("categoria"),rs.getString("preparacao"),rs.getString("base_medida"),rs.getBoolean("custom"),rs.getString("source_name")));
  return new Page<>(rows,page,size,total,(int)Math.ceil((double)total/size));
 }
 public Optional<FoodDetail> find(UUID user,UUID foodId){
  var rows=jdbc.query("""
   SELECT BIN_TO_UUID(a.id) id,a.nome,a.marca,a.categoria,a.preparacao,a.base_medida,a.densidade_g_ml,
   (a.proprietario_usuario_id IS NOT NULL) custom,f.nome source_name,f.versao_base,f.atribuicao
   FROM alimentos a LEFT JOIN fontes_nutricionais f ON f.id=a.fonte_nutricional_id
   WHERE a.id=UUID_TO_BIN(:id) AND a.status='ATIVO' AND a.excluido_em IS NULL
   AND (a.proprietario_usuario_id IS NULL OR a.proprietario_usuario_id=UUID_TO_BIN(:u))
   """,new MapSqlParameterSource().addValue("id",foodId.toString()).addValue("u",user.toString()),
   (rs,n)->new FoodDetail(UUID.fromString(rs.getString("id")),rs.getString("nome"),rs.getString("marca"),
    rs.getString("categoria"),rs.getString("preparacao"),rs.getString("base_medida"),rs.getBigDecimal("densidade_g_ml"),
    rs.getBoolean("custom"),rs.getString("source_name"),rs.getString("versao_base"),rs.getString("atribuicao"),
    nutrients(foodId),portions(foodId)));
  return rows.stream().findFirst();
 }
 private List<NutrientValue> nutrients(UUID id){return jdbc.query("""
  SELECT n.codigo,n.nome,n.unidade,an.quantidade_por_100 FROM alimento_nutrientes an
  JOIN nutrientes n ON n.id=an.nutriente_id WHERE an.alimento_id=UUID_TO_BIN(:id) ORDER BY n.codigo
  """,Map.of("id",id.toString()),(rs,n)->new NutrientValue(rs.getString("codigo"),rs.getString("nome"),rs.getString("unidade"),rs.getBigDecimal("quantidade_por_100")));}
 private List<FoodPortion> portions(UUID id){return jdbc.query("""
  SELECT BIN_TO_UUID(id) id,nome,quantidade_referencia,unidade_referencia,equivalente_gramas,equivalente_ml,padrao
  FROM porcoes_alimentos WHERE alimento_id=UUID_TO_BIN(:id) ORDER BY padrao DESC,nome
  """,Map.of("id",id.toString()),(rs,n)->new FoodPortion(UUID.fromString(rs.getString("id")),rs.getString("nome"),
   rs.getBigDecimal("quantidade_referencia"),rs.getString("unidade_referencia"),rs.getBigDecimal("equivalente_gramas"),
   rs.getBigDecimal("equivalente_ml"),rs.getBoolean("padrao")));}
 @Transactional public UUID createPrivate(UUID user,CreateFoodRequest r){
  UUID id=UUID.randomUUID();
  jdbc.update("""
   INSERT INTO alimentos(id,proprietario_usuario_id,fonte_nutricional_id,nome,marca,categoria,preparacao,base_medida,densidade_g_ml,status)
   VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:u),NULL,:name,:brand,:category,:preparation,:base,:density,'ATIVO')
   """,new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",user.toString()).addValue("name",r.name().trim())
   .addValue("brand",r.brand()).addValue("category",r.category()).addValue("preparation",r.preparation())
   .addValue("base",r.baseMeasure()).addValue("density",r.densityGramsPerMl()));
  for(NutrientInput n:r.nutrients()){
   UUID nutrientId=nutrientId(n.code());
   if(nutrientId==null)throw new IllegalArgumentException("Código de nutriente não cadastrado: "+n.code());
   jdbc.update("INSERT INTO alimento_nutrientes(alimento_id,nutriente_id,quantidade_por_100) VALUES(UUID_TO_BIN(:food),UUID_TO_BIN(:nutrient),:value)",
    new MapSqlParameterSource().addValue("food",id.toString()).addValue("nutrient",nutrientId.toString()).addValue("value",n.quantityPer100()));
  }
  if(r.portions()!=null)for(PortionInput p:r.portions())jdbc.update("""
   INSERT INTO porcoes_alimentos(id,alimento_id,nome,quantidade_referencia,unidade_referencia,equivalente_gramas,equivalente_ml,padrao)
   VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:food),:name,:quantity,:unit,:grams,:ml,:standard)
   """,new MapSqlParameterSource().addValue("id",UUID.randomUUID().toString()).addValue("food",id.toString())
    .addValue("name",p.name().trim()).addValue("quantity",p.referenceQuantity()).addValue("unit",p.referenceUnit())
    .addValue("grams",p.equivalentGrams()).addValue("ml",p.equivalentMl()).addValue("standard",p.standard()));
  return id;
 }
 public UUID nutrientId(String code){
  List<UUID> ids=jdbc.query("SELECT BIN_TO_UUID(id) FROM nutrientes WHERE codigo=:code",Map.of("code",code),(rs,n)->UUID.fromString(rs.getString(1)));
  return ids.stream().findFirst().orElse(null);
 }
 public Optional<FoodPortion> findPortion(UUID foodId,UUID portionId){
  return portions(foodId).stream().filter(p->p.id().equals(portionId)).findFirst();
 }
 public String userTimeZone(UUID user){return jdbc.queryForObject("SELECT fuso_horario FROM usuarios WHERE id=UUID_TO_BIN(:u)",Map.of("u",user.toString()),String.class);}
}
