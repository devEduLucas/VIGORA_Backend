package com.fitness.fitness_api.training.service;
import com.fitness.fitness_api.shared.api.ApiException;
import com.fitness.fitness_api.training.dto.TrainingDtos.*;
import com.fitness.fitness_api.training.repository.ExerciseCatalogRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
public class ExerciseCatalogService {
 private final ExerciseCatalogRepository repository;
 public ExerciseCatalogService(ExerciseCatalogRepository repository){this.repository=repository;}
 @Transactional(readOnly=true) public Page<ExerciseSummary> search(UUID u,String q,String c,int p,int s){if(p<0||s<1||s>100)throw ApiException.badRequest("INVALID_PAGE","Parâmetros de paginação inválidos.");return repository.search(u,q==null?"":q.trim(),c==null?"":c,p,s);}
 @Transactional(readOnly=true) public ExerciseDetail get(UUID u,UUID e){return repository.findExercise(u,e).orElseThrow(()->ApiException.notFound("EXERCISE_NOT_FOUND","Exercício não encontrado."));}
 @Transactional(readOnly=true) public List<ReferenceItem> muscleGroups(){return repository.muscleGroups();}
 @Transactional(readOnly=true) public List<ReferenceItem> equipment(){return repository.equipment();}
 @Transactional public ExerciseDetail create(UUID u,CreateExerciseRequest r){UUID id=UUID.randomUUID();try{repository.createExercise(u,id,r);}catch(DataIntegrityViolationException ex){throw ApiException.conflict("EXERCISE_SLUG_ALREADY_EXISTS","Já existe um exercício com esse identificador no seu catálogo.");}return repository.findExerciseById(u,id).orElseThrow(()->new IllegalStateException("Created exercise could not be reloaded."));}
 @Transactional public VariationSummary createVariation(UUID u,UUID e,CreateVariationRequest r){
  if(!repository.exerciseVisible(u,e))throw ApiException.notFound("EXERCISE_NOT_FOUND","Exercício não encontrado.");
  if(!repository.equipmentActive(r.mainEquipmentId()))throw ApiException.badRequest("INVALID_EQUIPMENT","O equipamento principal informado não está disponível.");
  if(r.muscles()!=null&&r.muscles().stream().map(MuscleInput::muscleGroupId).distinct().count()!=r.muscles().size())throw ApiException.badRequest("DUPLICATE_MUSCLE_GROUP","Um grupo muscular não pode ser repetido na mesma variação.");
  if(r.muscles()!=null&&r.muscles().stream().anyMatch(m->!repository.muscleGroupExists(m.muscleGroupId())))throw ApiException.badRequest("INVALID_MUSCLE_GROUP","Um dos grupos musculares informados não existe.");
  List<UUID> a=r.accessoryEquipmentIds()==null?List.of():r.accessoryEquipmentIds();
  if(a.stream().distinct().count()!=a.size()||a.contains(r.mainEquipmentId()))throw ApiException.badRequest("INVALID_ACCESSORY_EQUIPMENT","Os equipamentos auxiliares devem ser únicos e diferentes do principal.");
  if(a.stream().anyMatch(id->!repository.equipmentActive(id)))throw ApiException.badRequest("INVALID_ACCESSORY_EQUIPMENT","Um dos equipamentos auxiliares não está disponível.");
  UUID id=UUID.randomUUID();try{repository.createVariation(u,e,id,r);}catch(DataIntegrityViolationException ex){throw ApiException.conflict("VARIATION_ALREADY_EXISTS","Já existe uma variação com esse identificador.");}
  return repository.findVariation(u,e,id).orElseThrow(()->new IllegalStateException("Created variation could not be reloaded."));
 }
}
