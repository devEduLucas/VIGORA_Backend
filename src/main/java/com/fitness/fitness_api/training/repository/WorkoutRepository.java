package com.fitness.fitness_api.training.repository;

import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.*;

@Repository
public class WorkoutRepository {
 private final NamedParameterJdbcTemplate jdbc;
 public WorkoutRepository(NamedParameterJdbcTemplate jdbc){this.jdbc=jdbc;}

 public Page<WorkoutSummary> search(UUID userId,int page,int size){
  var p=new MapSqlParameterSource().addValue("u",userId.toString()).addValue("limit",size).addValue("offset",(long)page*size);
  Long total=jdbc.queryForObject("SELECT COUNT(*) FROM fichas_treino WHERE usuario_id=UUID_TO_BIN(:u) AND excluido_em IS NULL",p,Long.class);
  List<WorkoutSummary> rows=jdbc.query("""
   SELECT BIN_TO_UUID(id) id,nome,descricao,ativa,versao,criado_em,atualizado_em
   FROM fichas_treino WHERE usuario_id=UUID_TO_BIN(:u) AND excluido_em IS NULL
   ORDER BY atualizado_em DESC LIMIT :limit OFFSET :offset
   """,p,(rs,n)->new WorkoutSummary(UUID.fromString(rs.getString("id")),rs.getString("nome"),rs.getString("descricao"),
    rs.getBoolean("ativa"),rs.getInt("versao"),instant(rs.getTimestamp("criado_em")),instant(rs.getTimestamp("atualizado_em"))));
  return new Page<>(rows,page,size,total,(int)Math.ceil((double)total/size));
 }

 public Optional<WorkoutDetail> find(UUID userId,UUID workoutId){
  List<WorkoutDetail> result=jdbc.query("""
   SELECT BIN_TO_UUID(id) id,nome,descricao,ativa,versao,criado_em,atualizado_em
   FROM fichas_treino WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u) AND excluido_em IS NULL
   """,new MapSqlParameterSource().addValue("id",workoutId.toString()).addValue("u",userId.toString()),
   (rs,n)->new WorkoutDetail(UUID.fromString(rs.getString("id")),rs.getString("nome"),rs.getString("descricao"),
    rs.getBoolean("ativa"),rs.getInt("versao"),days(workoutId),instant(rs.getTimestamp("criado_em")),instant(rs.getTimestamp("atualizado_em"))));
  return result.stream().findFirst();
 }

 private List<WorkoutDay> days(UUID workoutId){
  List<UUID> ids=jdbc.query("SELECT BIN_TO_UUID(id) FROM dias_treino WHERE ficha_treino_id=UUID_TO_BIN(:id) ORDER BY ordem",
   Map.of("id",workoutId.toString()),(rs,n)->UUID.fromString(rs.getString(1)));
  List<WorkoutDay> result=new ArrayList<>();
  for(UUID id:ids){
   result.addAll(jdbc.query("""
    SELECT BIN_TO_UUID(id) id,nome,ordem,observacoes FROM dias_treino WHERE id=UUID_TO_BIN(:id)
    """,Map.of("id",id.toString()),(rs,n)->new WorkoutDay(UUID.fromString(rs.getString("id")),rs.getString("nome"),rs.getInt("ordem"),rs.getString("observacoes"),exercises(id))));
  }
  return result;
 }

 private List<WorkoutExercise> exercises(UUID dayId){
  return jdbc.query("""
   SELECT BIN_TO_UUID(et.id) id,BIN_TO_UUID(et.variacao_exercicio_id) variation_id,e.nome exercise_name,v.nome variation_name,
    et.ordem,et.descanso_padrao_segundos,et.observacoes
   FROM exercicios_treino et JOIN variacoes_exercicios v ON v.id=et.variacao_exercicio_id
   JOIN exercicios e ON e.id=v.exercicio_id WHERE et.dia_treino_id=UUID_TO_BIN(:id) ORDER BY et.ordem
   """,Map.of("id",dayId.toString()),(rs,n)->new WorkoutExercise(UUID.fromString(rs.getString("id")),
    UUID.fromString(rs.getString("variation_id")),rs.getString("exercise_name"),rs.getString("variation_name"),
    rs.getInt("ordem"),(Integer)rs.getObject("descanso_padrao_segundos"),rs.getString("observacoes"),
    prescriptions(UUID.fromString(rs.getString("id")))));
 }

 private List<PrescriptionInput> prescriptions(UUID exerciseId){
  return jdbc.query("""
   SELECT ordem,repeticoes_min,repeticoes_max,carga_alvo_kg,descanso_segundos,duracao_segundos,distancia_m,rpe_alvo,observacoes
   FROM prescricoes_series WHERE exercicio_treino_id=UUID_TO_BIN(:id) ORDER BY ordem
   """,Map.of("id",exerciseId.toString()),(rs,n)->new PrescriptionInput(rs.getInt("ordem"),
    (Integer)rs.getObject("repeticoes_min"),(Integer)rs.getObject("repeticoes_max"),rs.getBigDecimal("carga_alvo_kg"),
    (Integer)rs.getObject("descanso_segundos"),(Integer)rs.getObject("duracao_segundos"),rs.getBigDecimal("distancia_m"),
    rs.getBigDecimal("rpe_alvo"),rs.getString("observacoes")));
 }

 @Transactional public UUID create(UUID u,CreateWorkoutRequest r){
  UUID id=UUID.randomUUID();
  jdbc.update("INSERT INTO fichas_treino(id,usuario_id,nome,descricao,ativa,versao) VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:u),:n,:d,TRUE,1)",
   new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()).addValue("n",r.name().trim()).addValue("d",r.description()));
  return id;
 }
 @Transactional public boolean update(UUID u,UUID id,UpdateWorkoutRequest r){
  return jdbc.update("UPDATE fichas_treino SET nome=:n,descricao=:d,ativa=:a,versao=versao+1 WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u) AND excluido_em IS NULL",
   new MapSqlParameterSource().addValue("n",r.name().trim()).addValue("d",r.description()).addValue("a",r.active()).addValue("id",id.toString()).addValue("u",u.toString()))==1;
 }
 @Transactional public boolean delete(UUID u,UUID id){
  return jdbc.update("UPDATE fichas_treino SET excluido_em=CURRENT_TIMESTAMP(6),ativa=FALSE,versao=versao+1 WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u) AND excluido_em IS NULL",
   new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()))==1;
 }
 @Transactional public UUID createDay(UUID u,UUID workoutId,CreateDayRequest r){
  if(!lockWorkout(u,workoutId))return null;
  Integer order=jdbc.queryForObject("SELECT COALESCE(MAX(ordem),0)+1 FROM dias_treino WHERE ficha_treino_id=UUID_TO_BIN(:id)",
   Map.of("id",workoutId.toString()),Integer.class);
  UUID id=UUID.randomUUID();
  jdbc.update("INSERT INTO dias_treino(id,ficha_treino_id,nome,ordem,observacoes) VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:w),:n,:o,:notes)",
   new MapSqlParameterSource().addValue("id",id.toString()).addValue("w",workoutId.toString()).addValue("n",r.name().trim()).addValue("o",order).addValue("notes",r.notes()));
  jdbc.update("UPDATE fichas_treino SET versao=versao+1 WHERE id=UUID_TO_BIN(:id)",Map.of("id",workoutId.toString()));
  return id;
 }
 @Transactional public UUID addExercise(UUID u,UUID dayId,AddWorkoutExerciseRequest r){
  UUID workoutId=lockDay(u,dayId);
  if(workoutId==null)return null;
  if(!variationVisible(u,r.variationId()))return null;
  Integer order=jdbc.queryForObject("SELECT COALESCE(MAX(ordem),0)+1 FROM exercicios_treino WHERE dia_treino_id=UUID_TO_BIN(:id)",Map.of("id",dayId.toString()),Integer.class);
  UUID id=UUID.randomUUID();
  jdbc.update("INSERT INTO exercicios_treino(id,dia_treino_id,variacao_exercicio_id,ordem,descanso_padrao_segundos,observacoes) VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:day),UUID_TO_BIN(:variation),:o,:rest,:notes)",
   new MapSqlParameterSource().addValue("id",id.toString()).addValue("day",dayId.toString()).addValue("variation",r.variationId().toString()).addValue("o",order).addValue("rest",r.defaultRestSeconds()).addValue("notes",r.notes()));
  for(PrescriptionInput p:r.prescriptions()){
   jdbc.update("INSERT INTO prescricoes_series(id,exercicio_treino_id,ordem,repeticoes_min,repeticoes_max,carga_alvo_kg,descanso_segundos,duracao_segundos,distancia_m,rpe_alvo,observacoes) VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:exercise),:o,:min,:max,:load,:rest,:duration,:distance,:rpe,:notes)",
    new MapSqlParameterSource().addValue("id",UUID.randomUUID().toString()).addValue("exercise",id.toString()).addValue("o",p.order()).addValue("min",p.repsMin()).addValue("max",p.repsMax()).addValue("load",p.targetLoadKg()).addValue("rest",p.restSeconds()).addValue("duration",p.durationSeconds()).addValue("distance",p.distanceMeters()).addValue("rpe",p.targetRpe()).addValue("notes",p.notes()));
  }
  jdbc.update("UPDATE fichas_treino SET versao=versao+1 WHERE id=UUID_TO_BIN(:id)",Map.of("id",workoutId.toString()));
  return id;
 }
 @Transactional public boolean deleteDay(UUID u,UUID dayId){
  UUID workout=lockDay(u,dayId);if(workout==null)return false;
  jdbc.update("DELETE FROM dias_treino WHERE id=UUID_TO_BIN(:id)",Map.of("id",dayId.toString()));
  jdbc.update("UPDATE fichas_treino SET versao=versao+1 WHERE id=UUID_TO_BIN(:id)",Map.of("id",workout.toString()));return true;
 }
 @Transactional public boolean deleteExercise(UUID u,UUID exerciseId){
  List<UUID> day=jdbc.query("""
   SELECT BIN_TO_UUID(d.id) FROM exercicios_treino et JOIN dias_treino d ON d.id=et.dia_treino_id
   JOIN fichas_treino w ON w.id=d.ficha_treino_id WHERE et.id=UUID_TO_BIN(:id) AND w.usuario_id=UUID_TO_BIN(:u) AND w.excluido_em IS NULL
   FOR UPDATE
   """,new MapSqlParameterSource().addValue("id",exerciseId.toString()).addValue("u",u.toString()),(rs,n)->UUID.fromString(rs.getString(1)));
  if(day.isEmpty())return false;
  jdbc.update("DELETE FROM exercicios_treino WHERE id=UUID_TO_BIN(:id)",Map.of("id",exerciseId.toString()));
  jdbc.update("UPDATE fichas_treino w JOIN dias_treino d ON d.ficha_treino_id=w.id SET w.versao=w.versao+1 WHERE d.id=UUID_TO_BIN(:id)",Map.of("id",day.get(0).toString()));return true;
 }
 public boolean ownsWorkout(UUID u,UUID id){return !jdbc.query("SELECT 1 FROM fichas_treino WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u) AND excluido_em IS NULL",new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()),(rs,n)->rs.getInt(1)).isEmpty();}
 private boolean lockWorkout(UUID u,UUID id){
  return !jdbc.query("SELECT 1 FROM fichas_treino WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u) AND excluido_em IS NULL FOR UPDATE",
   new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()),(rs,n)->rs.getInt(1)).isEmpty();
 }
 private UUID lockDay(UUID u,UUID dayId){
  List<UUID> ids=jdbc.query("""
   SELECT BIN_TO_UUID(w.id) FROM fichas_treino w JOIN dias_treino d ON d.ficha_treino_id=w.id
   WHERE d.id=UUID_TO_BIN(:day) AND w.usuario_id=UUID_TO_BIN(:u) AND w.excluido_em IS NULL
   FOR UPDATE
   """,new MapSqlParameterSource().addValue("day",dayId.toString()).addValue("u",u.toString()),
   (rs,n)->UUID.fromString(rs.getString(1)));
  return ids.stream().findFirst().orElse(null);
 }
 public UUID workoutIdForDay(UUID d,UUID u){ return dayWorkoutId(u,d); }
 public UUID workoutIdForExercise(UUID exerciseId,UUID userId){
  List<UUID> ids=jdbc.query("""
   SELECT BIN_TO_UUID(w.id) FROM exercicios_treino et JOIN dias_treino d ON d.id=et.dia_treino_id
   JOIN fichas_treino w ON w.id=d.ficha_treino_id
   WHERE et.id=UUID_TO_BIN(:id) AND w.usuario_id=UUID_TO_BIN(:u) AND w.excluido_em IS NULL
   """,new MapSqlParameterSource().addValue("id",exerciseId.toString()).addValue("u",userId.toString()),
   (rs,n)->UUID.fromString(rs.getString(1)));
  return ids.stream().findFirst().orElse(null);
 }
 private UUID dayWorkoutId(UUID u,UUID d){
  List<UUID> ids=jdbc.query("SELECT BIN_TO_UUID(w.id) FROM fichas_treino w JOIN dias_treino d ON d.ficha_treino_id=w.id WHERE d.id=UUID_TO_BIN(:d) AND w.usuario_id=UUID_TO_BIN(:u) AND w.excluido_em IS NULL",
   new MapSqlParameterSource().addValue("d",d.toString()).addValue("u",u.toString()),(rs,n)->UUID.fromString(rs.getString(1)));
  return ids.stream().findFirst().orElse(null);
 }
 private boolean variationVisible(UUID u,UUID v){return !jdbc.query("""
  SELECT 1 FROM variacoes_exercicios v JOIN exercicios e ON e.id=v.exercicio_id
  WHERE v.id=UUID_TO_BIN(:id) AND v.status='ATIVO' AND v.excluido_em IS NULL AND e.status='ATIVO' AND e.excluido_em IS NULL
  AND (v.proprietario_usuario_id IS NULL OR v.proprietario_usuario_id=UUID_TO_BIN(:u))
  AND (e.proprietario_usuario_id IS NULL OR e.proprietario_usuario_id=UUID_TO_BIN(:u))
  """,new MapSqlParameterSource().addValue("id",v.toString()).addValue("u",u.toString()),(rs,n)->rs.getInt(1)).isEmpty();}
 private static Instant instant(Timestamp t){return t==null?null:t.toInstant();}
}
