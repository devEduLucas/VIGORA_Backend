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
public class TrainingSessionRepository {
 private final NamedParameterJdbcTemplate jdbc;
 public TrainingSessionRepository(NamedParameterJdbcTemplate jdbc){this.jdbc=jdbc;}

 public void lockUser(UUID userId){
  List<Integer> rows=jdbc.query("SELECT 1 FROM usuarios WHERE id=UUID_TO_BIN(:u) AND status='ATIVO' FOR UPDATE",
   Map.of("u",userId.toString()),(rs,n)->rs.getInt(1));
  if(rows.isEmpty())throw new IllegalArgumentException("Usuário não está ativo.");
 }
 public Optional<String> payloadHash(UUID userId,UUID sessionId){
  List<String> hashes=jdbc.query("SELECT payload_hash FROM sessoes_treino WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u)",
   new MapSqlParameterSource().addValue("id",sessionId.toString()).addValue("u",userId.toString()),(rs,n)->rs.getString(1));
  return hashes.stream().findFirst();
 }
 public SessionDetail find(UUID userId,UUID sessionId){
  List<SessionDetail> rows=jdbc.query("""
   SELECT BIN_TO_UUID(id) id,status,iniciada_em,finalizada_em,fuso_horario_snapshot,observacoes,percepcao_esforco,
   nome_ficha_snapshot,nome_dia_snapshot,peso_kg_snapshot,calorias_estimadas
   FROM sessoes_treino WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u)
   """,new MapSqlParameterSource().addValue("id",sessionId.toString()).addValue("u",userId.toString()),
   (rs,n)->new SessionDetail(UUID.fromString(rs.getString("id")),rs.getString("status"),instant(rs.getTimestamp("iniciada_em")),
    instant(rs.getTimestamp("finalizada_em")),rs.getString("fuso_horario_snapshot"),rs.getString("observacoes"),
    rs.getBigDecimal("percepcao_esforco"),rs.getString("nome_ficha_snapshot"),rs.getString("nome_dia_snapshot"),
    rs.getBigDecimal("peso_kg_snapshot"),rs.getBigDecimal("calorias_estimadas"),exercises(sessionId)));
  if(rows.isEmpty())return null;
  return rows.get(0);
 }
 private List<SessionExercise> exercises(UUID sessionId){
  return jdbc.query("""
   SELECT BIN_TO_UUID(id) id,BIN_TO_UUID(variacao_exercicio_id) variation_id,ordem,nome_exercicio_snapshot,
   nome_variacao_snapshot,equipamento_principal_snapshot,met_snapshot,grupos_musculares_snapshot,iniciado_em,finalizado_em,observacoes
   FROM exercicios_sessao WHERE sessao_treino_id=UUID_TO_BIN(:id) ORDER BY ordem
   """,Map.of("id",sessionId.toString()),(rs,n)->new SessionExercise(UUID.fromString(rs.getString("id")),
    uuidOrNull(rs.getString("variation_id")),rs.getInt("ordem"),rs.getString("nome_exercicio_snapshot"),
    rs.getString("nome_variacao_snapshot"),rs.getString("equipamento_principal_snapshot"),rs.getBigDecimal("met_snapshot"),
    rs.getString("grupos_musculares_snapshot"),instant(rs.getTimestamp("iniciado_em")),instant(rs.getTimestamp("finalizado_em")),rs.getString("observacoes"),
    sessionPrescriptions(UUID.fromString(rs.getString("id"))),sets(UUID.fromString(rs.getString("id")))));
 }
 private List<PrescriptionInput> sessionPrescriptions(UUID exerciseId){
  return jdbc.query("""
   SELECT ordem,repeticoes_min,repeticoes_max,carga_alvo_kg,descanso_segundos,duracao_segundos,distancia_m,rpe_alvo
   FROM prescricoes_sessao WHERE exercicio_sessao_id=UUID_TO_BIN(:id) ORDER BY ordem
   """,Map.of("id",exerciseId.toString()),(rs,n)->new PrescriptionInput(rs.getInt("ordem"),
    (Integer)rs.getObject("repeticoes_min"),(Integer)rs.getObject("repeticoes_max"),rs.getBigDecimal("carga_alvo_kg"),
    (Integer)rs.getObject("descanso_segundos"),(Integer)rs.getObject("duracao_segundos"),rs.getBigDecimal("distancia_m"),
    rs.getBigDecimal("rpe_alvo"),null));
 }
 private List<SessionSet> sets(UUID exerciseId){
  return jdbc.query("""
   SELECT BIN_TO_UUID(id) id,ordem,tipo_serie,repeticoes,carga_kg,descanso_segundos,duracao_segundos,
   distancia_m,rpe,rir,concluida_em,observacoes FROM series_sessao
   WHERE exercicio_sessao_id=UUID_TO_BIN(:id) ORDER BY ordem
   """,Map.of("id",exerciseId.toString()),(rs,n)->new SessionSet(UUID.fromString(rs.getString("id")),rs.getInt("ordem"),
    rs.getString("tipo_serie"),(Integer)rs.getObject("repeticoes"),rs.getBigDecimal("carga_kg"),
    (Integer)rs.getObject("descanso_segundos"),(Integer)rs.getObject("duracao_segundos"),rs.getBigDecimal("distancia_m"),
    rs.getBigDecimal("rpe"),rs.getBigDecimal("rir"),instant(rs.getTimestamp("concluida_em")),rs.getString("observacoes")));
 }

 public long count(UUID userId){return jdbc.queryForObject("SELECT COUNT(*) FROM sessoes_treino WHERE usuario_id=UUID_TO_BIN(:u)",Map.of("u",userId.toString()),Long.class);}
 public List<SessionSummary> history(UUID userId,int page,int size){
  return jdbc.query("""
   SELECT BIN_TO_UUID(id) id,status,iniciada_em,finalizada_em,nome_ficha_snapshot,nome_dia_snapshot,peso_kg_snapshot,calorias_estimadas
   FROM sessoes_treino WHERE usuario_id=UUID_TO_BIN(:u) ORDER BY iniciada_em DESC LIMIT :limit OFFSET :offset
   """,new MapSqlParameterSource().addValue("u",userId.toString()).addValue("limit",size).addValue("offset",(long)page*size),
   (rs,n)->new SessionSummary(UUID.fromString(rs.getString("id")),rs.getString("status"),instant(rs.getTimestamp("iniciada_em")),
    instant(rs.getTimestamp("finalizada_em")),rs.getString("nome_ficha_snapshot"),rs.getString("nome_dia_snapshot"),
    rs.getBigDecimal("peso_kg_snapshot"),rs.getBigDecimal("calorias_estimadas")));
 }

 @Transactional public void create(UUID userId,SessionSyncRequest r,String hash){
  WorkoutSnapshot workout=workoutSnapshot(userId,r.workoutId(),r.workoutDayId());
  BigDecimalSnapshot weight=latestWeight(userId);
  jdbc.update("""
   INSERT INTO sessoes_treino(id,usuario_id,ficha_treino_id,dia_treino_id,nome_ficha_snapshot,nome_dia_snapshot,
   fuso_horario_snapshot,status,iniciada_em,observacoes,peso_kg_snapshot,payload_hash)
   VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:u),UUID_TO_BIN(:workout),UUID_TO_BIN(:day),:workoutName,:dayName,:zone,'EM_ANDAMENTO',
   :started,:notes,:weight,:hash)
   """,new MapSqlParameterSource().addValue("id",r.id().toString()).addValue("u",userId.toString())
   .addValue("workout",r.workoutId()==null?null:uuidBinary(r.workoutId())).addValue("day",r.workoutDayId()==null?null:uuidBinary(r.workoutDayId()))
   .addValue("workoutName",workout.workoutName()).addValue("dayName",workout.dayName()).addValue("zone",r.timeZone())
   .addValue("started",Timestamp.from(r.startedAt())).addValue("notes",r.notes()).addValue("weight",weight.value()).addValue("hash",hash));
  for(SessionExerciseInput e:r.exercises())createExercise(userId,r,e);
 }

 private void createExercise(UUID userId,SessionSyncRequest session,SessionExerciseInput e){
  VariationSnapshot v=variationSnapshot(userId,e.variationId());
  if(v==null)throw new IllegalArgumentException("A variação informada não existe ou não pertence ao usuário.");
  if(e.workoutExerciseId()!=null){
   if(session.workoutDayId()==null)throw new IllegalArgumentException("Um exercício prescrito só pode ser sincronizado quando a sessão referencia a ficha e o dia de origem.");
   boolean valid=!jdbc.query("""
    SELECT 1 FROM exercicios_treino et JOIN dias_treino d ON d.id=et.dia_treino_id
    JOIN fichas_treino w ON w.id=d.ficha_treino_id WHERE et.id=UUID_TO_BIN(:exercise)
    AND et.variacao_exercicio_id=UUID_TO_BIN(:variation) AND w.usuario_id=UUID_TO_BIN(:u)
    AND w.excluido_em IS NULL AND (:day IS NULL OR d.id=UUID_TO_BIN(:day))
    """,new MapSqlParameterSource().addValue("exercise",e.workoutExerciseId().toString()).addValue("variation",e.variationId().toString())
     .addValue("u",userId.toString()).addValue("day",session.workoutDayId()==null?null:uuidBinary(session.workoutDayId())),
    (rs,n)->rs.getInt(1)).isEmpty();
   if(!valid)throw new IllegalArgumentException("O exercício planejado não pertence à ficha do usuário ou não corresponde à variação.");
  }
  jdbc.update("""
   INSERT INTO exercicios_sessao(id,sessao_treino_id,exercicio_treino_id,variacao_exercicio_id,ordem,
   nome_exercicio_snapshot,nome_variacao_snapshot,equipamento_principal_snapshot,grupos_musculares_snapshot,
   instrucoes_snapshot,met_snapshot,iniciado_em,finalizado_em,observacoes)
   VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:session),UUID_TO_BIN(:planned),UUID_TO_BIN(:variation),:ordem,:exerciseName,:variationName,
   :equipment,:muscles,:instructions,:met,:started,:finished,:notes)
   """,new MapSqlParameterSource().addValue("id",e.id().toString()).addValue("session",session.id().toString())
   .addValue("planned",e.workoutExerciseId()==null?null:uuidBinary(e.workoutExerciseId()))
   .addValue("variation",e.variationId().toString()).addValue("ordem",e.order()).addValue("exerciseName",v.exerciseName())
   .addValue("variationName",v.variationName()).addValue("equipment",v.equipment()).addValue("muscles",v.musclesJson())
   .addValue("instructions",v.instructions()).addValue("met",v.met()).addValue("started",e.startedAt()==null?null:Timestamp.from(e.startedAt()))
   .addValue("finished",e.finishedAt()==null?null:Timestamp.from(e.finishedAt())).addValue("notes",e.notes()));
  if(e.workoutExerciseId()!=null)copyPrescriptions(e.workoutExerciseId(),e.id());
  for(SessionSetInput s:e.sets()){
   jdbc.update("""
    INSERT INTO series_sessao(id,exercicio_sessao_id,ordem,tipo_serie,repeticoes,carga_kg,descanso_segundos,
    duracao_segundos,distancia_m,rpe,rir,concluida_em,observacoes)
    VALUES(UUID_TO_BIN(:id),UUID_TO_BIN(:exercise),:ordem,:type,:reps,:load,:rest,:duration,:distance,:rpe,:rir,:completed,:notes)
    """,new MapSqlParameterSource().addValue("id",s.id().toString()).addValue("exercise",e.id().toString())
    .addValue("ordem",s.order()).addValue("type",s.type()).addValue("reps",s.reps()).addValue("load",s.loadKg())
    .addValue("rest",s.restSeconds()).addValue("duration",s.durationSeconds()).addValue("distance",s.distanceMeters())
    .addValue("rpe",s.rpe()).addValue("rir",s.rir()).addValue("completed",s.completedAt()==null?null:Timestamp.from(s.completedAt()))
    .addValue("notes",s.notes()));
  }
 }

 private void copyPrescriptions(UUID workoutExerciseId,UUID sessionExerciseId){
  jdbc.update("""
   INSERT INTO prescricoes_sessao(id,exercicio_sessao_id,ordem,repeticoes_min,repeticoes_max,carga_alvo_kg,
   descanso_segundos,duracao_segundos,distancia_m,rpe_alvo)
   SELECT UUID_TO_BIN(UUID()),UUID_TO_BIN(:sessionExercise),ordem,repeticoes_min,repeticoes_max,carga_alvo_kg,
   descanso_segundos,duracao_segundos,distancia_m,rpe_alvo FROM prescricoes_series
   WHERE exercicio_treino_id=UUID_TO_BIN(:planned)
   """,new MapSqlParameterSource().addValue("sessionExercise",sessionExerciseId.toString()).addValue("planned",workoutExerciseId.toString()));
 }

 @Transactional public boolean complete(UUID u,UUID id,Instant finished,java.math.BigDecimal effort,String notes,java.math.BigDecimal calories){
  return jdbc.update("""
   UPDATE sessoes_treino SET status='CONCLUIDA',finalizada_em=:finished,percepcao_esforco=:effort,
   observacoes=COALESCE(:notes,observacoes),calorias_estimadas=:calories
   WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u) AND status='EM_ANDAMENTO' AND iniciada_em<=:finished
   """,new MapSqlParameterSource().addValue("finished",Timestamp.from(finished)).addValue("effort",effort)
   .addValue("notes",notes).addValue("calories",calories).addValue("id",id.toString()).addValue("u",u.toString()))==1;
 }
 @Transactional public boolean cancel(UUID u,UUID id,Instant now){
  return jdbc.update("UPDATE sessoes_treino SET status='CANCELADA',finalizada_em=:now WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u) AND status='EM_ANDAMENTO'",
   new MapSqlParameterSource().addValue("now",Timestamp.from(now)).addValue("id",id.toString()).addValue("u",u.toString()))==1;
 }
 public List<ExerciseDuration> exerciseDurations(UUID userId,UUID sessionId){
  return jdbc.query("""
   SELECT es.met_snapshot,es.iniciado_em,es.finalizado_em,
   COALESCE(SUM(ss.duracao_segundos),0) set_duration
   FROM exercicios_sessao es JOIN sessoes_treino s ON s.id=es.sessao_treino_id
   LEFT JOIN series_sessao ss ON ss.exercicio_sessao_id=es.id
   WHERE s.id=UUID_TO_BIN(:id) AND s.usuario_id=UUID_TO_BIN(:u)
   GROUP BY es.id,es.met_snapshot,es.iniciado_em,es.finalizado_em
   """,new MapSqlParameterSource().addValue("id",sessionId.toString()).addValue("u",userId.toString()),
   (rs,n)->new ExerciseDuration(rs.getBigDecimal("met_snapshot"),instant(rs.getTimestamp("iniciado_em")),
    instant(rs.getTimestamp("finalizado_em")),rs.getLong("set_duration")));
 }
 public BigDecimalSnapshot sessionWeight(UUID u,UUID id){
  List<BigDecimalSnapshot> v=jdbc.query("SELECT peso_kg_snapshot FROM sessoes_treino WHERE id=UUID_TO_BIN(:id) AND usuario_id=UUID_TO_BIN(:u)",
   new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()),(rs,n)->new BigDecimalSnapshot(rs.getBigDecimal(1)));
  return v.isEmpty()?new BigDecimalSnapshot(null):v.get(0);
 }
 private WorkoutSnapshot workoutSnapshot(UUID u,UUID workoutId,UUID dayId){
  if(workoutId==null&&dayId==null)return new WorkoutSnapshot(null,null);
  if(workoutId==null||dayId==null)throw new IllegalArgumentException("A ficha e o dia de treino devem ser informados juntos.");
  List<WorkoutSnapshot> rows=jdbc.query("""
   SELECT w.nome workout_name,d.nome day_name FROM fichas_treino w JOIN dias_treino d ON d.ficha_treino_id=w.id
   WHERE w.id=UUID_TO_BIN(:w) AND d.id=UUID_TO_BIN(:d) AND w.usuario_id=UUID_TO_BIN(:u)
   AND w.excluido_em IS NULL AND w.ativa=TRUE
   """,new MapSqlParameterSource().addValue("w",workoutId.toString()).addValue("d",dayId.toString()).addValue("u",u.toString()),
   (rs,n)->new WorkoutSnapshot(rs.getString("workout_name"),rs.getString("day_name")));
  if(rows.isEmpty())throw new IllegalArgumentException("A ficha ou o dia não pertencem ao usuário ou estão inativos.");
  return rows.get(0);
 }
 private BigDecimalSnapshot latestWeight(UUID u){
  List<BigDecimalSnapshot> rows=jdbc.query("""
   SELECT peso_kg FROM medidas_corporais WHERE usuario_id=UUID_TO_BIN(:u) AND peso_kg IS NOT NULL
   ORDER BY medido_em DESC LIMIT 1
   """,Map.of("u",u.toString()),(rs,n)->new BigDecimalSnapshot(rs.getBigDecimal(1)));
  return rows.isEmpty()?new BigDecimalSnapshot(null):rows.get(0);
 }
 private VariationSnapshot variationSnapshot(UUID u,UUID id){
  List<VariationSnapshot> rows=jdbc.query("""
   SELECT e.nome exercise_name,v.nome variation_name,eq.nome equipment,v.met,v.instrucoes_execucao instructions,
   (SELECT JSON_ARRAYAGG(JSON_OBJECT('nome',g.nome,'papel',vg.papel)) FROM variacao_grupos_musculares vg JOIN grupos_musculares g ON g.id=vg.grupo_muscular_id WHERE vg.variacao_id=v.id) muscles
   FROM variacoes_exercicios v JOIN exercicios e ON e.id=v.exercicio_id
   JOIN equipamentos eq ON eq.id=v.equipamento_principal_id
   WHERE v.id=UUID_TO_BIN(:id) AND v.status='ATIVO' AND v.excluido_em IS NULL
   AND e.status='ATIVO' AND e.excluido_em IS NULL
   AND (v.proprietario_usuario_id IS NULL OR v.proprietario_usuario_id=UUID_TO_BIN(:u))
   AND (e.proprietario_usuario_id IS NULL OR e.proprietario_usuario_id=UUID_TO_BIN(:u))
   """,new MapSqlParameterSource().addValue("id",id.toString()).addValue("u",u.toString()),
   (rs,n)->new VariationSnapshot(rs.getString("exercise_name"),rs.getString("variation_name"),rs.getString("equipment"),
    rs.getBigDecimal("met"),rs.getString("instructions"),rs.getString("muscles")));
  return rows.stream().findFirst().orElse(null);
 }
 private static UUID uuidOrNull(String v){return v==null?null:UUID.fromString(v);}
 private static String uuidBinary(UUID id){return id.toString();}
 private static Instant instant(Timestamp t){return t==null?null:t.toInstant();}
 public record ExerciseDuration(java.math.BigDecimal met,Instant started,Instant finished,long setDurationSeconds){}
 private record WorkoutSnapshot(String workoutName,String dayName){}
 private record VariationSnapshot(String exerciseName,String variationName,String equipment,java.math.BigDecimal met,String instructions,String musclesJson){}
 public record BigDecimalSnapshot(java.math.BigDecimal value){}
}
