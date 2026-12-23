package com.fitness.fitness_api.training.service;
import com.fitness.fitness_api.shared.api.ApiException;
import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import com.fitness.fitness_api.training.repository.TrainingSessionRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
public class TrainingSessionService {
 private final TrainingSessionRepository repository;
 public TrainingSessionService(TrainingSessionRepository repository){this.repository=repository;}

 @Transactional public SessionDetail sync(UUID userId,SessionSyncRequest request){
  validate(request);
  try{repository.lockUser(userId);}catch(IllegalArgumentException ex){throw ApiException.notFound("USER_NOT_FOUND",ex.getMessage());}
  String hash=TrainingSessionRules.payloadHash(request.toString());
  Optional<String> existing=repository.payloadHash(userId,request.id());
  if(existing.isPresent()){
   if(hash.equals(existing.get()))return get(userId,request.id());
   throw ApiException.conflict("IDEMPOTENCY_KEY_REUSED","O identificador da sessão já foi utilizado com outro conteúdo.");
  }
  try{repository.create(userId,request,hash);}
  catch(DataIntegrityViolationException ex){throw ApiException.conflict("ACTIVE_SESSION_EXISTS","Já existe uma sessão em andamento para este usuário.");}
  catch(IllegalArgumentException ex){throw ApiException.badRequest("INVALID_SESSION",ex.getMessage());}
  return get(userId,request.id());
 }

 @Transactional public SessionDetail complete(UUID userId,UUID id,CompleteSessionRequest request){
  SessionDetail current=get(userId,id);
  if(!"EM_ANDAMENTO".equals(current.status()))throw ApiException.conflict("SESSION_NOT_ACTIVE","A sessão não está em andamento.");
  if(request.finishedAt().isBefore(current.startedAt()))throw ApiException.badRequest("INVALID_SESSION_FINISH","A finalização não pode ocorrer antes do início.");
  BigDecimal weight=current.weightKgSnapshot();
  BigDecimal calories=null;
  if(weight!=null){
   BigDecimal total=BigDecimal.ZERO;
   boolean hasValidatedMet=false;
   for(var duration:repository.exerciseDurations(userId,id)){
    long seconds=duration.finished()!=null&&duration.started()!=null
      ? Math.max(0,Duration.between(duration.started(),duration.finished()).getSeconds())
      : duration.setDurationSeconds();
    BigDecimal estimate=TrainingSessionRules.estimateCalories(duration.met(),weight,seconds);
    if(estimate!=null){total=total.add(estimate);hasValidatedMet=true;}
   }
   calories=hasValidatedMet?total:null;
  }
  if(!repository.complete(userId,id,request.finishedAt(),request.perceivedEffort(),request.notes(),calories))
    throw ApiException.conflict("SESSION_STATE_CHANGED","A sessão foi alterada por outra operação.");
  return get(userId,id);
 }

 @Transactional public SessionDetail cancel(UUID userId,UUID id){
  get(userId,id);
  if(!repository.cancel(userId,id,Instant.now()))throw ApiException.conflict("SESSION_NOT_ACTIVE","A sessão não está em andamento.");
  return get(userId,id);
 }
 @Transactional(readOnly=true) public SessionDetail get(UUID u,UUID id){
  SessionDetail result=repository.find(u,id);
  if(result==null)throw ApiException.notFound("SESSION_NOT_FOUND","Sessão de treino não encontrada.");
  return result;
 }
 @Transactional(readOnly=true) public Page<SessionSummary> history(UUID u,int page,int size){
  if(page<0||size<1||size>100)throw ApiException.badRequest("INVALID_PAGE","Parâmetros de paginação inválidos.");
  long total=repository.count(u);List<SessionSummary> content=repository.history(u,page,size);
  return new Page<>(content,page,size,total,(int)Math.ceil((double)total/size));
 }
 private void validate(SessionSyncRequest r){
  try{ZoneId.of(r.timeZone());}catch(DateTimeException ex){throw ApiException.badRequest("INVALID_TIME_ZONE","Fuso horário inválido.");}
  if(r.startedAt().isAfter(Instant.now().plusSeconds(60)))throw ApiException.badRequest("INVALID_SESSION_START","O início da sessão não pode estar no futuro.");
  if((r.workoutId()==null)!=(r.workoutDayId()==null))throw ApiException.badRequest("INVALID_WORKOUT_REFERENCE","Ficha e dia devem ser informados juntos.");
  if(r.exercises().stream().anyMatch(e->e.workoutExerciseId()!=null)&&r.workoutDayId()==null)
   throw ApiException.badRequest("INVALID_PLANNED_EXERCISE","Exercícios planejados exigem referência à ficha e ao dia de origem.");
  if(r.exercises().stream().map(SessionExerciseInput::id).distinct().count()!=r.exercises().size())
    throw ApiException.badRequest("DUPLICATE_SESSION_EXERCISE","IDs de exercícios devem ser únicos na sessão.");
  List<UUID> allSetIds=r.exercises().stream().flatMap(e->e.sets().stream()).map(SessionSetInput::id).toList();
  if(allSetIds.stream().distinct().count()!=allSetIds.size())
    throw ApiException.badRequest("DUPLICATE_SESSION_SET","IDs de séries devem ser únicos em toda a sessão.");
  if(r.exercises().stream().map(SessionExerciseInput::order).distinct().count()!=r.exercises().size())
    throw ApiException.badRequest("DUPLICATE_SESSION_EXERCISE_ORDER","A ordem dos exercícios deve ser única.");
  for(SessionExerciseInput e:r.exercises()){
   if(e.startedAt()!=null&&e.finishedAt()!=null&&e.finishedAt().isBefore(e.startedAt()))
    throw ApiException.badRequest("INVALID_EXERCISE_DATES","O fim do exercício não pode anteceder o início.");
   if(e.sets().stream().map(SessionSetInput::order).distinct().count()!=e.sets().size())
    throw ApiException.badRequest("DUPLICATE_SET_ORDER","A ordem das séries deve ser única.");
  }
 }
}
