package com.fitness.fitness_api.identity.service;
import com.fitness.fitness_api.identity.dto.ProfileDtos.*;
import com.fitness.fitness_api.identity.repository.ProfileRepository;
import com.fitness.fitness_api.identity.repository.ProfileRepository.ProfileRow;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import java.math.BigDecimal;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;
@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {
 @Mock ProfileRepository repository;
 @InjectMocks ProfileService service;
 @Test void calculatesBmiFromLatestMeasuredWeightAndHeightInCentimeters(){
  UUID id=UUID.randomUUID();
  when(repository.profile(id)).thenReturn(new ProfileRow(id,"Test User","user@example.com",null,
   new BigDecimal("180.00"),"MODERADO","America/Sao_Paulo",new BigDecimal("80.00")));
  ProfileResponse result=service.get(id);
  assertEquals(new BigDecimal("24.69"),result.bodyMassIndex());
 }
 @Test void doesNotCalculateBmiWithoutBothHeightAndWeight(){
  UUID id=UUID.randomUUID();
  when(repository.profile(id)).thenReturn(new ProfileRow(id,"Test User","user@example.com",null,
   null,null,"America/Sao_Paulo",null));
  assertNull(service.get(id).bodyMassIndex());
 }
}
