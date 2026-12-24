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
  MapSqlParameterSource p=new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString());
  List<WorkoutState> rows=jdbc.query("""
   SELECT nome,descricao,ativa FROM fichas_treino
   WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u) AND excluido_em IS NULL
   FOR UPDATE
   """,p,(rs,n)->new WorkoutState(rs.getString("nome"),rs.getString("descricao"),rs.getBoolean("ativa")));
  if(rows.isEmpty())return false;
  WorkoutState current=rows.getFirst();
  String name=r.name().trim();
  if(Objects.equals(current.name(),name)&&Objects.equals(current.description(),r.description())
      &&current.active()==r.active())return true;
  return jdbc.update("""
   UPDATE fichas_treino SET nome=:name,descricao=:description,ativa=:active,
    versao=versao+1,atualizado_em=UTC_TIMESTAMP(6)
   WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u) AND excluido_em IS NULL
   """,new MapSqlParameterSource().addValue("name",name).addValue("description",r.description())
    .addValue("active",r.active()).addValue("id",id.toString()).addValue("u",u.toString()))==1;
 }
 @Transactional public boolean delete(UUID u,UUID id){
  return jdbc.update("UPDATE fichas_treino SET excluido_em=CURRENT_TIMESTAMP(6),ativa=FALSE,versao=versao+1 WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u) AND excluido_em IS NULL",
   new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()))==1;
 }
 @Transactional public UUID createDay(UUID u,UUID workoutId,CreateDayRequest r){
  if(!lockWorkout(u,workoutId))return null;
  Integer dayCount=jdbc.queryForObject("SELECT COUNT(*) FROM dias_treino WHERE ficha_treino_id=UUID_TO_BIN(:id)",
   Map.of("id",workoutId.toString()),Integer.class);
  if(dayCount!=null&&dayCount>=100)throw new IllegalStateException("Workout day limit reached.");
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
  Integer exerciseCount=jdbc.queryForObject("SELECT COUNT(*) FROM exercicios_treino WHERE dia_treino_id=UUID_TO_BIN(:id)",Map.of("id",dayId.toString()),Integer.class);
  if(exerciseCount!=null&&exerciseCount>=100)throw new IllegalStateException("Workout exercise limit reached.");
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
  FOR UPDATE
  """,new MapSqlParameterSource().addValue("id",v.toString()).addValue("u",u.toString()),(rs,n)->rs.getInt(1)).isEmpty();}
 private static Instant instant(Timestamp t){return t==null?null:t.toInstant();}

 @Transactional
 public UUID updateDay(UUID userId, UUID dayId, UpdateDayRequest request) {
  UUID workoutId = lockDay(userId, dayId);
  if (workoutId == null) return null;
  List<DayState> rows=jdbc.query("""
   SELECT nome,observacoes FROM dias_treino
   WHERE id=UUID_TO_BIN(:dayId) AND ficha_treino_id=UUID_TO_BIN(:workoutId)
   FOR UPDATE
   """,new MapSqlParameterSource().addValue("dayId",dayId.toString())
    .addValue("workoutId",workoutId.toString()),
   (rs,n)->new DayState(rs.getString("nome"),rs.getString("observacoes")));
  if(rows.isEmpty())return null;
  String name=request.name().trim();
  DayState current=rows.getFirst();
  if(Objects.equals(current.name(),name)&&Objects.equals(current.notes(),request.notes()))return workoutId;
  jdbc.update("""
   UPDATE dias_treino SET nome=:name,observacoes=:notes,atualizado_em=UTC_TIMESTAMP(6)
   WHERE id=UUID_TO_BIN(:dayId) AND ficha_treino_id=UUID_TO_BIN(:workoutId)
   """,new MapSqlParameterSource().addValue("name",name).addValue("notes",request.notes())
    .addValue("dayId",dayId.toString()).addValue("workoutId",workoutId.toString()));
  incrementWorkoutVersion(workoutId);
  return workoutId;
 }

 @Transactional
 public boolean reorderDays(UUID userId, UUID workoutId, List<UUID> orderedIds) {
  if (!lockWorkout(userId, workoutId)) return false;
  List<UUID> currentIds = jdbc.query("""
   SELECT BIN_TO_UUID(id) FROM dias_treino
   WHERE ficha_treino_id=UUID_TO_BIN(:workoutId) ORDER BY ordem
   """, Map.of("workoutId", workoutId.toString()),
   (rs, row) -> UUID.fromString(rs.getString(1)));
  if (!sameMembers(currentIds, orderedIds) || currentIds.size() > 100) return false;
  if (currentIds.equals(orderedIds)) return true;
  if (orderedIds.isEmpty()) return true;
  jdbc.update("""
   UPDATE dias_treino SET ordem=ordem+10000
   WHERE ficha_treino_id=UUID_TO_BIN(:workoutId)
   """, Map.of("workoutId", workoutId.toString()));
  for (int index = 0; index < orderedIds.size(); index++) {
   jdbc.update("""
    UPDATE dias_treino SET ordem=:order, atualizado_em=UTC_TIMESTAMP(6)
    WHERE id=UUID_TO_BIN(:dayId) AND ficha_treino_id=UUID_TO_BIN(:workoutId)
    """, new MapSqlParameterSource()
    .addValue("order", index + 1)
    .addValue("dayId", orderedIds.get(index).toString())
    .addValue("workoutId", workoutId.toString()));
  }
  incrementWorkoutVersion(workoutId);
  return true;
 }

 @Transactional
 public UUID updateWorkoutExercise(UUID userId, UUID exerciseId, UpdateWorkoutExerciseRequest request) {
  List<PlannedExerciseState> rows = jdbc.query("""
   SELECT BIN_TO_UUID(w.id) workout_id,BIN_TO_UUID(et.variacao_exercicio_id) variation_id,
          et.descanso_padrao_segundos default_rest,et.observacoes notes
   FROM exercicios_treino et
   JOIN dias_treino d ON d.id=et.dia_treino_id
   JOIN fichas_treino w ON w.id=d.ficha_treino_id
   WHERE et.id=UUID_TO_BIN(:exerciseId)
     AND w.usuario_id=UUID_TO_BIN(:userId)
     AND w.excluido_em IS NULL
   FOR UPDATE
   """, new MapSqlParameterSource()
   .addValue("exerciseId", exerciseId.toString())
   .addValue("userId", userId.toString()),
   (rs, row) -> new PlannedExerciseState(
    UUID.fromString(rs.getString("workout_id")),
    UUID.fromString(rs.getString("variation_id")),
    (Integer)rs.getObject("default_rest"),
    rs.getString("notes")));
  if (rows.isEmpty()) return null;
  PlannedExerciseState current=rows.getFirst();
  UUID workoutId=current.workoutId();

  boolean variationChanged=!current.variationId().equals(request.variationId());
  if (variationChanged && !variationVisible(userId, request.variationId())) return null;

  List<PrescriptionInput> currentPrescriptions=prescriptions(exerciseId);
  boolean prescriptionsChanged=!samePrescriptions(currentPrescriptions,request.prescriptions());
  boolean exerciseChanged=variationChanged
      || !Objects.equals(current.defaultRestSeconds(),request.defaultRestSeconds())
      || !Objects.equals(current.notes(),request.notes());
  if(!exerciseChanged&&!prescriptionsChanged)return workoutId;

  if(exerciseChanged){
   jdbc.update("""
    UPDATE exercicios_treino
    SET variacao_exercicio_id=UUID_TO_BIN(:variationId),
        descanso_padrao_segundos=:defaultRest,
        observacoes=:notes
    WHERE id=UUID_TO_BIN(:exerciseId)
    """, new MapSqlParameterSource()
    .addValue("variationId", request.variationId().toString())
    .addValue("defaultRest", request.defaultRestSeconds())
    .addValue("notes", request.notes())
    .addValue("exerciseId", exerciseId.toString()));
  }

  if(prescriptionsChanged){
   jdbc.update("DELETE FROM prescricoes_series WHERE exercicio_treino_id=UUID_TO_BIN(:id)",
    Map.of("id", exerciseId.toString()));
   insertPrescriptions(exerciseId, request.prescriptions());
  }
  incrementWorkoutVersion(workoutId);
  return workoutId;
 }

 @Transactional
 public boolean reorderExercises(UUID userId, UUID dayId, List<UUID> orderedIds) {
  UUID workoutId = lockDay(userId, dayId);
  if (workoutId == null) return false;
  List<UUID> currentIds = jdbc.query("""
   SELECT BIN_TO_UUID(id) FROM exercicios_treino
   WHERE dia_treino_id=UUID_TO_BIN(:dayId) ORDER BY ordem
   """, Map.of("dayId", dayId.toString()),
   (rs, row) -> UUID.fromString(rs.getString(1)));
  if (!sameMembers(currentIds, orderedIds) || currentIds.size() > 100) return false;
  if (currentIds.equals(orderedIds)) return true;
  if (orderedIds.isEmpty()) return true;
  jdbc.update("""
   UPDATE exercicios_treino SET ordem=ordem+10000
   WHERE dia_treino_id=UUID_TO_BIN(:dayId)
   """, Map.of("dayId", dayId.toString()));
  for (int index = 0; index < orderedIds.size(); index++) {
   jdbc.update("""
    UPDATE exercicios_treino SET ordem=:order
    WHERE id=UUID_TO_BIN(:exerciseId) AND dia_treino_id=UUID_TO_BIN(:dayId)
    """, new MapSqlParameterSource()
    .addValue("order", index + 1)
    .addValue("exerciseId", orderedIds.get(index).toString())
    .addValue("dayId", dayId.toString()));
  }
  incrementWorkoutVersion(workoutId);
  return true;
 }

 private void insertPrescriptions(UUID exerciseId, List<PrescriptionInput> prescriptions) {
  for (PrescriptionInput prescription : prescriptions) {
   jdbc.update("""
    INSERT INTO prescricoes_series(
      id, exercicio_treino_id, ordem, repeticoes_min, repeticoes_max, carga_alvo_kg,
      descanso_segundos, duracao_segundos, distancia_m, rpe_alvo, observacoes
    )
    VALUES(
      UUID_TO_BIN(:id), UUID_TO_BIN(:exerciseId), :order, :repsMin, :repsMax, :load,
      :rest, :duration, :distance, :rpe, :notes
    )
    """, new MapSqlParameterSource()
    .addValue("id", UUID.randomUUID().toString())
    .addValue("exerciseId", exerciseId.toString())
    .addValue("order", prescription.order())
    .addValue("repsMin", prescription.repsMin())
    .addValue("repsMax", prescription.repsMax())
    .addValue("load", prescription.targetLoadKg())
    .addValue("rest", prescription.restSeconds())
    .addValue("duration", prescription.durationSeconds())
    .addValue("distance", prescription.distanceMeters())
    .addValue("rpe", prescription.targetRpe())
    .addValue("notes", prescription.notes()));
  }
 }

 private void incrementWorkoutVersion(UUID workoutId) {
  jdbc.update("""
   UPDATE fichas_treino SET versao=versao+1, atualizado_em=UTC_TIMESTAMP(6)
   WHERE id=UUID_TO_BIN(:id)
   """, Map.of("id", workoutId.toString()));
 }

 private boolean samePrescriptions(List<PrescriptionInput> current,List<PrescriptionInput> requested){
  if(current.size()!=requested.size())return false;
  List<PrescriptionInput> requestedByOrder=requested.stream()
   .sorted(Comparator.comparingInt(PrescriptionInput::order)).toList();
  for(int i=0;i<current.size();i++){
   PrescriptionInput a=current.get(i),b=requestedByOrder.get(i);
   if(a.order()!=b.order()
       ||!Objects.equals(a.repsMin(),b.repsMin())
       ||!Objects.equals(a.repsMax(),b.repsMax())
       ||!sameDecimal(a.targetLoadKg(),b.targetLoadKg())
       ||!Objects.equals(a.restSeconds(),b.restSeconds())
       ||!Objects.equals(a.durationSeconds(),b.durationSeconds())
       ||!sameDecimal(a.distanceMeters(),b.distanceMeters())
       ||!sameDecimal(a.targetRpe(),b.targetRpe())
       ||!Objects.equals(a.notes(),b.notes()))return false;
  }
  return true;
 }

 private boolean sameMembers(List<UUID> current, List<UUID> requested) {
  if (requested == null || current.size() != requested.size()) return false;
  if (new HashSet<>(requested).size() != requested.size()) return false;
  return new HashSet<>(current).equals(new HashSet<>(requested));
 }

 private static boolean sameDecimal(java.math.BigDecimal left,java.math.BigDecimal right){
  return left==right||(left!=null&&right!=null&&left.compareTo(right)==0);
 }

 private record WorkoutState(String name,String description,boolean active){}
 private record DayState(String name,String notes){}
 private record PlannedExerciseState(UUID workoutId,UUID variationId,Integer defaultRestSeconds,String notes){}
}
