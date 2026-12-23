package com.fitness.fitness_api.training.service;
import com.fitness.fitness_api.shared.api.ApiException;
import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import com.fitness.fitness_api.training.repository.WorkoutRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
@Service
public class WorkoutService {
 private final WorkoutRepository repository;
 public WorkoutService(WorkoutRepository repository){this.repository=repository;}
 @Transactional(readOnly=true) public Page<WorkoutSummary> search(UUID u,int p,int s){validatePage(p,s);return repository.search(u,p,s);}
 @Transactional(readOnly=true) public WorkoutDetail get(UUID u,UUID id){return repository.find(u,id).orElseThrow(()->ApiException.notFound("WORKOUT_NOT_FOUND","Ficha de treino não encontrada."));}
 @Transactional public WorkoutDetail create(UUID u,CreateWorkoutRequest r){return get(u,repository.create(u,r));}
 @Transactional public WorkoutDetail update(UUID u,UUID id,UpdateWorkoutRequest r){if(!repository.update(u,id,r))throw ApiException.notFound("WORKOUT_NOT_FOUND","Ficha de treino não encontrada.");return get(u,id);}
 @Transactional public void delete(UUID u,UUID id){if(!repository.delete(u,id))throw ApiException.notFound("WORKOUT_NOT_FOUND","Ficha de treino não encontrada.");}
 @Transactional public WorkoutDetail createDay(UUID u,UUID id,CreateDayRequest r){if(repository.createDay(u,id,r)==null)throw ApiException.notFound("WORKOUT_NOT_FOUND","Ficha de treino não encontrada.");return get(u,id);}
 @Transactional public WorkoutDetail addExercise(UUID u,UUID day,AddWorkoutExerciseRequest r){
  if(r.prescriptions().stream().map(PrescriptionInput::order).distinct().count()!=r.prescriptions().size())throw ApiException.badRequest("DUPLICATE_PRESCRIPTION_ORDER","A ordem das prescrições deve ser única.");
  if(r.prescriptions().stream().anyMatch(p->p.repsMin()!=null&&p.repsMax()!=null&&p.repsMax()<p.repsMin()))throw ApiException.badRequest("INVALID_REPETITION_RANGE","O máximo de repetições não pode ser menor que o mínimo.");
  UUID workout=repository.workoutIdForDay(day,u);
  if(workout==null)throw ApiException.notFound("WORKOUT_DAY_NOT_FOUND","Dia de treino não encontrado.");
  if(repository.addExercise(u,day,r)==null)throw ApiException.badRequest("INVALID_VARIATION","A variação não existe ou não pertence ao usuário.");
  return get(u,workout);
 }
 @Transactional public WorkoutDetail deleteDay(UUID u,UUID day){UUID id=repository.workoutIdForDay(day,u);if(id==null)throw ApiException.notFound("WORKOUT_DAY_NOT_FOUND","Dia de treino não encontrado.");repository.deleteDay(u,day);return get(u,id);}
 @Transactional public WorkoutDetail deleteExercise(UUID u,UUID exercise){UUID id=repository.workoutIdForExercise(exercise,u);if(id==null)throw ApiException.notFound("WORKOUT_EXERCISE_NOT_FOUND","Exercício da ficha não encontrado.");repository.deleteExercise(u,exercise);return get(u,id);}
 private void validatePage(int p,int s){if(p<0||s<1||s>100)throw ApiException.badRequest("INVALID_PAGE","Parâmetros de paginação inválidos.");}
}
