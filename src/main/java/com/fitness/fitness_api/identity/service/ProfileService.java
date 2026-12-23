package com.fitness.fitness_api.identity.service;
import com.fitness.fitness_api.identity.dto.ProfileDtos.*;
import com.fitness.fitness_api.identity.repository.ProfileRepository;
import com.fitness.fitness_api.identity.repository.ProfileRepository.ProfileRow;
import com.fitness.fitness_api.shared.api.ApiException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.*;
import java.time.*;
import java.util.*;

@Service
public class ProfileService {
 private final ProfileRepository repository;
 public ProfileService(ProfileRepository repository){this.repository=repository;}
 @Transactional(readOnly=true) public ProfileResponse get(UUID u){
  ProfileRow p=repository.profile(u);if(p==null)throw ApiException.notFound("USER_NOT_FOUND","Usuário não encontrado.");
  BigDecimal bmi=p.latestWeight()==null||p.height()==null?null:p.latestWeight().divide(p.height().divide(new BigDecimal("100"),8,RoundingMode.HALF_UP).pow(2),2,RoundingMode.HALF_UP);
  return new ProfileResponse(p.id(),p.name(),p.email(),p.birthDate(),p.height(),p.activity(),p.timeZone(),p.latestWeight(),bmi);
 }
 @Transactional public ProfileResponse update(UUID u,ProfileUpdateRequest r){
  if(repository.profile(u)==null)throw ApiException.notFound("USER_NOT_FOUND","Usuário não encontrado.");
  if(r.dateOfBirth()!=null&&r.dateOfBirth().isAfter(LocalDate.now()))throw ApiException.badRequest("INVALID_BIRTH_DATE","A data de nascimento não pode estar no futuro.");
  try{ZoneId.of(r.timeZone());}catch(DateTimeException ex){throw ApiException.badRequest("INVALID_TIME_ZONE","Fuso horário inválido.");}
  repository.update(u,r);return get(u);
 }
 @Transactional public Measure addMeasure(UUID u,MeasureRequest r){
  if(r.measuredAt().isAfter(Instant.now().plusSeconds(60)))throw ApiException.badRequest("INVALID_MEASURE_DATE","A data da medição não pode estar no futuro.");
  if(r.weightKg()==null&&r.bodyFatPercent()==null&&r.waistCm()==null&&r.hipCm()==null&&r.armCm()==null&&r.thighCm()==null)throw ApiException.badRequest("EMPTY_MEASURE","Informe ao menos uma medida corporal.");
  if(repository.profile(u)==null)throw ApiException.notFound("USER_NOT_FOUND","Usuário não encontrado.");
  UUID id=repository.addMeasure(u,r);
  return new Measure(id,r.measuredAt(),r.weightKg(),r.bodyFatPercent(),r.waistCm(),r.hipCm(),r.armCm(),r.thighCm(),r.notes());
 }
 @Transactional(readOnly=true) public Page<Measure> measures(UUID u,int page,int size){
  page(page,size);long total=repository.measureCount(u);return new Page<>(repository.measures(u,size,page*size),page,size,total,(int)Math.ceil((double)total/size));
 }
 @Transactional public Objective addObjective(UUID u,ObjectiveRequest r){
  if(r.endsOn()!=null&&r.endsOn().isBefore(r.startsOn()))throw ApiException.badRequest("INVALID_OBJECTIVE_PERIOD","A data final não pode anteceder a inicial.");
  UUID id=repository.addObjective(u,r);
  return repository.objectives(u).stream().filter(o->o.id().equals(id)).findFirst().orElseThrow();
 }
 @Transactional(readOnly=true) public List<Objective> objectives(UUID u){return repository.objectives(u);}
 @Transactional public void objectiveStatus(UUID u,UUID id,ObjectiveStatusRequest r){if(!repository.objectiveStatus(u,id,r.status()))throw ApiException.notFound("OBJECTIVE_NOT_FOUND","Objetivo não encontrado.");}
 @Transactional public Restriction addRestriction(UUID u,RestrictionRequest r){
  UUID id=repository.addRestriction(u,r);return repository.restrictions(u).stream().filter(x->x.id().equals(id)).findFirst().orElseThrow();
 }
 @Transactional(readOnly=true) public List<Restriction> restrictions(UUID u){return repository.restrictions(u);}
 @Transactional public void deleteRestriction(UUID u,UUID id){if(!repository.deleteRestriction(u,id))throw ApiException.notFound("RESTRICTION_NOT_FOUND","Restrição não encontrada.");}
 @Transactional public Consent addConsent(UUID u,ConsentRequest r){
  UUID id=repository.recordConsent(u,r);return repository.consents(u).stream().filter(x->x.id().equals(id)).findFirst().orElseThrow();
 }
 @Transactional(readOnly=true) public List<Consent> consents(UUID u){return repository.consents(u);}
 @Transactional public void revokeConsent(UUID u,UUID id){if(!repository.revokeConsent(u,id))throw ApiException.notFound("CONSENT_NOT_FOUND","Consentimento ativo não encontrado.");}
 private void page(int p,int s){if(p<0||s<1||s>100)throw ApiException.badRequest("INVALID_PAGE","Parâmetros de paginação inválidos.");}
 public record Page<T>(List<T> content,int page,int size,long totalElements,int totalPages){}
}
