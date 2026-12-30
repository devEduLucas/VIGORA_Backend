package com.fitness.fitness_api.identity.service;
import com.fitness.fitness_api.identity.dto.ProfileDtos.DeleteAccountRequest;
import com.fitness.fitness_api.identity.repository.AccountRepository;
import com.fitness.fitness_api.identity.service.GoogleIdTokenVerifier;
import com.fitness.fitness_api.shared.api.ApiException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
import java.util.UUID;
@Service
public class AccountService {
 private final AccountRepository repository;
 private final PasswordEncoder encoder;
 private final GoogleIdTokenVerifier googleTokenVerifier;

 public AccountService(AccountRepository repository,PasswordEncoder encoder,GoogleIdTokenVerifier googleTokenVerifier){
  this.repository=repository;
  this.encoder=encoder;
  this.googleTokenVerifier=googleTokenVerifier;
 }
 public Map<String,Object> export(UUID u){Map<String,Object> data=repository.export(u);if(data.get("user")==null||((java.util.List<?>)data.get("user")).isEmpty())throw ApiException.notFound("USER_NOT_FOUND","Usuário não encontrado.");data.put("exportedAt",java.time.Instant.now().toString());data.put("formatVersion","1.0");return data;}
 @Transactional public void delete(UUID u,DeleteAccountRequest request){
  String hash=repository.passwordHash(u);
  if(hash==null)throw ApiException.notFound("USER_NOT_FOUND","Usuário não encontrado.");

  boolean passwordProvided=request.password()!=null&&!request.password().isBlank();
  boolean googleTokenProvided=request.googleIdToken()!=null&&!request.googleIdToken().isBlank();
  if(passwordProvided==googleTokenProvided){
   throw ApiException.badRequest("ACCOUNT_CONFIRMATION_REQUIRED",
    "Confirme a exclusão com sua senha ou com a conta Google vinculada.");
  }

  boolean confirmed;
  if(passwordProvided){
   confirmed=encoder.matches(request.password(),hash);
  }else{
   GoogleIdTokenVerifier.VerifiedGoogleIdentity identity=googleTokenVerifier.verify(request.googleIdToken());
   String accountEmail=repository.email(u);
   confirmed=accountEmail!=null&&accountEmail.equalsIgnoreCase(identity.email());
  }
  if(!confirmed)throw ApiException.forbidden("ACCOUNT_CONFIRMATION_FAILED",
   "A confirmação de identidade não corresponde a esta conta.");

  repository.delete(u);
 }
}
