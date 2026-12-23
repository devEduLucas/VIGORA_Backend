package com.fitness.fitness_api.training.repository;
import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Repository
public class ExerciseCatalogRepository {
 private final NamedParameterJdbcTemplate jdbc;
 public ExerciseCatalogRepository(NamedParameterJdbcTemplate jdbc){this.jdbc=jdbc;}

 public Page<ExerciseSummary> search(UUID userId,String query,String category,int page,int size){
  String filters=" WHERE e.status='ATIVO' AND e.excluido_em IS NULL AND (e.proprietario_usuario_id IS NULL OR e.proprietario_usuario_id=UUID_TO_BIN(:userId)) AND (:query='' OR e.nome LIKE CONCAT('%',:query,'%') OR e.slug LIKE CONCAT('%',:query,'%')) AND (:category='' OR e.categoria=:category)";
  var p=new MapSqlParameterSource().addValue("userId",userId.toString()).addValue("query",query).addValue("category",category).addValue("limit",size).addValue("offset",(long)page*size);
  long total=jdbc.queryForObject("SELECT COUNT(*) FROM exercicios e"+filters,p,Long.class);
  List<ExerciseSummary> rows=jdbc.query("""
   SELECT BIN_TO_UUID(e.id) id,e.nome name,e.slug,e.descricao description,e.categoria category,e.nivel_dificuldade difficulty,
   (e.proprietario_usuario_id IS NOT NULL) custom,COUNT(DISTINCT v.id) variation_count
   FROM exercicios e LEFT JOIN variacoes_exercicios v ON v.exercicio_id=e.id AND v.status='ATIVO' AND v.excluido_em IS NULL
   AND (v.proprietario_usuario_id IS NULL OR v.proprietario_usuario_id=UUID_TO_BIN(:userId))
   """+filters+"""
   GROUP BY e.id,e.nome,e.slug,e.descricao,e.categoria,e.nivel_dificuldade,e.proprietario_usuario_id
   ORDER BY e.nome ASC LIMIT :limit OFFSET :offset
   """,p,(rs,n)->new ExerciseSummary(UUID.fromString(rs.getString("id")),rs.getString("name"),rs.getString("slug"),rs.getString("description"),rs.getString("category"),rs.getString("difficulty"),rs.getBoolean("custom"),rs.getLong("variation_count")));
  return new Page<>(rows,page,size,total,(int)Math.ceil((double)total/size));
 }

 public Optional<ExerciseDetail> findExercise(UUID userId,UUID exerciseId){
  List<ExerciseDetail> out=jdbc.query("""
   SELECT BIN_TO_UUID(e.id) id,e.nome name,e.slug,e.descricao description,e.categoria category,e.nivel_dificuldade difficulty,
   (e.proprietario_usuario_id IS NOT NULL) custom FROM exercicios e
   WHERE e.id=UUID_TO_BIN(:id) AND e.status='ATIVO' AND e.excluido_em IS NULL
   AND (e.proprietario_usuario_id IS NULL OR e.proprietario_usuario_id=UUID_TO_BIN(:userId))
   """,new MapSqlParameterSource().addValue("id",exerciseId.toString()).addValue("userId",userId.toString()),
   (rs,n)->new ExerciseDetail(UUID.fromString(rs.getString("id")),rs.getString("name"),rs.getString("slug"),rs.getString("description"),rs.getString("category"),rs.getString("difficulty"),rs.getBoolean("custom"),listVariations(userId,exerciseId)));
  return out.stream().findFirst();
 }
 public Optional<ExerciseDetail> findExerciseById(UUID userId,UUID exerciseId){return findExercise(userId,exerciseId);}

 public List<VariationSummary> listVariations(UUID userId,UUID exerciseId){
  return jdbc.query("""
   SELECT BIN_TO_UUID(v.id) id,BIN_TO_UUID(v.exercicio_id) exercise_id,v.nome name,v.slug,v.descricao description,
   v.instrucoes_execucao instructions,v.nivel_dificuldade difficulty,BIN_TO_UUID(v.equipamento_principal_id) main_equipment_id,
   ep.nome main_equipment,v.met,(v.proprietario_usuario_id IS NOT NULL) custom,
   (SELECT GROUP_CONCAT(CONCAT(g.nome,' (',vm.papel,')') ORDER BY vm.prioridade SEPARATOR ', ') FROM variacao_grupos_musculares vm JOIN grupos_musculares g ON g.id=vm.grupo_muscular_id WHERE vm.variacao_id=v.id) muscle_groups,
   (SELECT GROUP_CONCAT(ea.nome ORDER BY ea.nome SEPARATOR ', ') FROM variacao_equipamentos_auxiliares va JOIN equipamentos ea ON ea.id=va.equipamento_id WHERE va.variacao_id=v.id) accessory_equipment
   FROM variacoes_exercicios v JOIN equipamentos ep ON ep.id=v.equipamento_principal_id
   WHERE v.exercicio_id=UUID_TO_BIN(:exerciseId) AND v.status='ATIVO' AND v.excluido_em IS NULL
   AND (v.proprietario_usuario_id IS NULL OR v.proprietario_usuario_id=UUID_TO_BIN(:userId)) ORDER BY v.nome
   """,new MapSqlParameterSource().addValue("exerciseId",exerciseId.toString()).addValue("userId",userId.toString()),
   (rs,n)->new VariationSummary(UUID.fromString(rs.getString("id")),UUID.fromString(rs.getString("exercise_id")),rs.getString("name"),rs.getString("slug"),rs.getString("description"),rs.getString("instructions"),rs.getString("difficulty"),UUID.fromString(rs.getString("main_equipment_id")),rs.getString("main_equipment"),rs.getBigDecimal("met"),rs.getBoolean("custom"),rs.getString("muscle_groups"),rs.getString("accessory_equipment"),listMedia(UUID.fromString(rs.getString("id")))));
 }
 public Optional<VariationSummary> findVariation(UUID u,UUID e,UUID v){return listVariations(u,e).stream().filter(x->x.id().equals(v)).findFirst();}
 private List<MediaSummary> listMedia(UUID id){
  return jdbc.query("SELECT BIN_TO_UUID(id) id,tipo,provedor_armazenamento,chave_arquivo,chave_preview,formato,mime_type,duracao_segundos,principal,status FROM midias_variacao WHERE variacao_id=UUID_TO_BIN(:id) AND status='DISPONIVEL' ORDER BY principal DESC,ordem ASC",Map.of("id",id.toString()),(rs,n)->new MediaSummary(UUID.fromString(rs.getString("id")),rs.getString("tipo"),rs.getString("provedor_armazenamento"),rs.getString("chave_arquivo"),rs.getString("chave_preview"),rs.getString("formato"),rs.getString("mime_type"),rs.getBigDecimal("duracao_segundos"),rs.getBoolean("principal"),rs.getString("status")));
 }
 public List<ReferenceItem> muscleGroups(){return jdbc.query("SELECT BIN_TO_UUID(id) id,codigo,nome,regiao category FROM grupos_musculares ORDER BY nome",Map.of(),(rs,n)->new ReferenceItem(UUID.fromString(rs.getString("id")),rs.getString("codigo"),rs.getString("nome"),rs.getString("category"),null));}
 public List<ReferenceItem> equipment(){return jdbc.query("SELECT BIN_TO_UUID(id) id,codigo,nome,categoria,descricao FROM equipamentos WHERE ativo=TRUE ORDER BY nome",Map.of(),(rs,n)->new ReferenceItem(UUID.fromString(rs.getString("id")),rs.getString("codigo"),rs.getString("nome"),rs.getString("categoria"),rs.getString("descricao")));}
 public boolean exerciseVisible(UUID u,UUID e){return !jdbc.query("SELECT 1 FROM exercicios WHERE id=UUID_TO_BIN(:id) AND status='ATIVO' AND excluido_em IS NULL AND (proprietario_usuario_id IS NULL OR proprietario_usuario_id=UUID_TO_BIN(:userId))",new MapSqlParameterSource().addValue("id",e.toString()).addValue("userId",u.toString()),(rs,n)->rs.getInt(1)).isEmpty();}
 public boolean equipmentActive(UUID id){return !jdbc.query("SELECT 1 FROM equipamentos WHERE id=UUID_TO_BIN(:id) AND ativo=TRUE",Map.of("id",id.toString()),(rs,n)->rs.getInt(1)).isEmpty();}
 public boolean muscleGroupExists(UUID id){return !jdbc.query("SELECT 1 FROM grupos_musculares WHERE id=UUID_TO_BIN(:id)",Map.of("id",id.toString()),(rs,n)->rs.getInt(1)).isEmpty();}
 @Transactional public void createExercise(UUID u,UUID id,CreateExerciseRequest r){
  jdbc.update("INSERT INTO exercicios(id,proprietario_usuario_id,codigo_oficial,nome,slug,descricao,categoria,nivel_dificuldade,status) VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:u),NULL,:name,:slug,:description,:category,:difficulty,'ATIVO')",
   new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()).addValue("name",r.name().trim()).addValue("slug",r.slug()).addValue("description",r.description()).addValue("category",r.category()).addValue("difficulty",r.difficulty()));
 }
 @Transactional public void createVariation(UUID u,UUID e,UUID id,CreateVariationRequest r){
  jdbc.update("INSERT INTO variacoes_exercicios(id,exercicio_id,proprietario_usuario_id,nome,slug,descricao,instrucoes_execucao,nivel_dificuldade,equipamento_principal_id,met,status) VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:e),UUID_TO_BIN(:u),:name,:slug,:description,:instructions,:difficulty,UUID_TO_BIN(:equipment),NULL,'ATIVO')",
   new MapSqlParameterSource().addValue("id",id.toString()).addValue("e",e.toString()).addValue("u",u.toString()).addValue("name",r.name().trim()).addValue("slug",r.slug()).addValue("description",r.description()).addValue("instructions",r.instructions()).addValue("difficulty",r.difficulty()).addValue("equipment",r.mainEquipmentId().toString()));
  if(r.muscles()!=null)for(MuscleInput m:r.muscles())jdbc.update("INSERT INTO variacao_grupos_musculares(variacao_id,grupo_muscular_id,papel,prioridade,nivel_ativacao) VALUES(UUID_TO_BIN(:v),UUID_TO_BIN(:m),:role,:priority,:activation)",new MapSqlParameterSource().addValue("v",id.toString()).addValue("m",m.muscleGroupId().toString()).addValue("role",m.role()).addValue("priority",m.priority()).addValue("activation",m.activationLevel()));
  if(r.accessoryEquipmentIds()!=null)for(UUID accessory:r.accessoryEquipmentIds())jdbc.update("INSERT INTO variacao_equipamentos_auxiliares(variacao_id,equipamento_id) VALUES(UUID_TO_BIN(:v),UUID_TO_BIN(:e))",new MapSqlParameterSource().addValue("v",id.toString()).addValue("e",accessory.toString()));
 }

 @Transactional public boolean updatePrivateExercise(UUID u,UUID id,UpdateExerciseRequest r){
  List<Integer> owned = jdbc.query("""
   SELECT 1 FROM exercicios
   WHERE id=UUID_TO_BIN(:id) AND proprietario_usuario_id=UUID_TO_BIN(:u)
    AND status='ATIVO' AND excluido_em IS NULL FOR UPDATE
   """,new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()),
   (rs,n)->rs.getInt(1));
  if(owned.isEmpty())return false;
  jdbc.update("""
   UPDATE exercicios SET nome=:name,slug=:slug,descricao=:description,categoria=:category,
    nivel_dificuldade=:difficulty,atualizado_em=UTC_TIMESTAMP(6)
   WHERE id=UUID_TO_BIN(:id) AND proprietario_usuario_id=UUID_TO_BIN(:u)
    AND status='ATIVO' AND excluido_em IS NULL
   """,new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString())
   .addValue("name",r.name().trim()).addValue("slug",r.slug()).addValue("description",r.description())
   .addValue("category",r.category()).addValue("difficulty",r.difficulty()));
  return true;
 }
 @Transactional public boolean softDeletePrivateExercise(UUID u,UUID id){
  int changed=jdbc.update("""
   UPDATE exercicios SET status='INATIVO',excluido_em=UTC_TIMESTAMP(6),atualizado_em=UTC_TIMESTAMP(6)
   WHERE id=UUID_TO_BIN(:id) AND proprietario_usuario_id=UUID_TO_BIN(:u)
    AND status='ATIVO' AND excluido_em IS NULL
   """,new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()));
  if(changed!=1)return false;
  jdbc.update("""
   UPDATE variacoes_exercicios SET status='INATIVO',excluido_em=UTC_TIMESTAMP(6),atualizado_em=UTC_TIMESTAMP(6)
   WHERE exercicio_id=UUID_TO_BIN(:id) AND proprietario_usuario_id=UUID_TO_BIN(:u)
    AND status='ATIVO' AND excluido_em IS NULL
   """,new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()));
  return true;
 }
 @Transactional public boolean updatePrivateVariation(UUID u,UUID exerciseId,UUID variationId,UpdateVariationRequest r){
  List<Integer> owned = jdbc.query("""
   SELECT 1 FROM variacoes_exercicios v JOIN exercicios parent ON parent.id=v.exercicio_id
   WHERE v.id=UUID_TO_BIN(:variation) AND v.exercicio_id=UUID_TO_BIN(:exercise)
    AND v.proprietario_usuario_id=UUID_TO_BIN(:u) AND v.status='ATIVO' AND v.excluido_em IS NULL
    AND parent.status='ATIVO' AND parent.excluido_em IS NULL
    AND (parent.proprietario_usuario_id IS NULL OR parent.proprietario_usuario_id=UUID_TO_BIN(:u))
   FOR UPDATE
   """,new MapSqlParameterSource().addValue("variation",variationId.toString())
    .addValue("exercise",exerciseId.toString()).addValue("u",u.toString()),(rs,n)->rs.getInt(1));
  if(owned.isEmpty())return false;
  jdbc.update("""
   UPDATE variacoes_exercicios SET nome=:name,slug=:slug,descricao=:description,
    instrucoes_execucao=:instructions,nivel_dificuldade=:difficulty,
    equipamento_principal_id=UUID_TO_BIN(:equipment),atualizado_em=UTC_TIMESTAMP(6)
   WHERE id=UUID_TO_BIN(:variation) AND exercicio_id=UUID_TO_BIN(:exercise)
    AND proprietario_usuario_id=UUID_TO_BIN(:u) AND status='ATIVO' AND excluido_em IS NULL
    AND EXISTS (
      SELECT 1 FROM exercicios parent
      WHERE parent.id=variacoes_exercicios.exercicio_id
       AND parent.status='ATIVO' AND parent.excluido_em IS NULL
       AND (parent.proprietario_usuario_id IS NULL OR parent.proprietario_usuario_id=UUID_TO_BIN(:u))
    )
   """,new MapSqlParameterSource().addValue("variation",variationId.toString())
   .addValue("exercise",exerciseId.toString()).addValue("u",u.toString())
   .addValue("name",r.name().trim()).addValue("slug",r.slug()).addValue("description",r.description())
   .addValue("instructions",r.instructions()).addValue("difficulty",r.difficulty())
   .addValue("equipment",r.mainEquipmentId().toString()));
  jdbc.update("DELETE FROM variacao_grupos_musculares WHERE variacao_id=UUID_TO_BIN(:id)",
   Map.of("id",variationId.toString()));
  jdbc.update("DELETE FROM variacao_equipamentos_auxiliares WHERE variacao_id=UUID_TO_BIN(:id)",
   Map.of("id",variationId.toString()));
  if(r.muscles()!=null)for(MuscleInput m:r.muscles()){
   jdbc.update("""
    INSERT INTO variacao_grupos_musculares(variacao_id,grupo_muscular_id,papel,prioridade,nivel_ativacao)
    VALUES(UUID_TO_BIN(:v),UUID_TO_BIN(:m),:role,:priority,:activation)
    """,new MapSqlParameterSource().addValue("v",variationId.toString())
    .addValue("m",m.muscleGroupId().toString()).addValue("role",m.role())
    .addValue("priority",m.priority()).addValue("activation",m.activationLevel()));
  }
  if(r.accessoryEquipmentIds()!=null)for(UUID accessory:r.accessoryEquipmentIds()){
   jdbc.update("""
    INSERT INTO variacao_equipamentos_auxiliares(variacao_id,equipamento_id)
    VALUES(UUID_TO_BIN(:v),UUID_TO_BIN(:e))
    """,new MapSqlParameterSource().addValue("v",variationId.toString()).addValue("e",accessory.toString()));
  }
  return true;
 }
 @Transactional public boolean softDeletePrivateVariation(UUID u,UUID exerciseId,UUID variationId){
  return jdbc.update("""
   UPDATE variacoes_exercicios SET status='INATIVO',excluido_em=UTC_TIMESTAMP(6),atualizado_em=UTC_TIMESTAMP(6)
   WHERE id=UUID_TO_BIN(:variation) AND exercicio_id=UUID_TO_BIN(:exercise)
    AND proprietario_usuario_id=UUID_TO_BIN(:u) AND status='ATIVO' AND excluido_em IS NULL
    AND EXISTS (
      SELECT 1 FROM exercicios parent
      WHERE parent.id=variacoes_exercicios.exercicio_id
       AND parent.status='ATIVO' AND parent.excluido_em IS NULL
       AND (parent.proprietario_usuario_id IS NULL OR parent.proprietario_usuario_id=UUID_TO_BIN(:u))
    )
   """,new MapSqlParameterSource().addValue("variation",variationId.toString())
   .addValue("exercise",exerciseId.toString()).addValue("u",u.toString()))==1;
 }
}
