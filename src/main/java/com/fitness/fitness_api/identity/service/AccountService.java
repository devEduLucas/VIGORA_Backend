package com.fitness.fitness_api.identity.service;
import com.fitness.fitness_api.identity.repository.AccountRepository;
import com.fitness.fitness_api.shared.api.ApiException;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.Map;
import java.util.UUID;
@Service
public class AccountService {
 private final AccountRepository repository;private final PasswordEncoder encoder;private final NamedParameterJdbcTemplate jdbc;
 public AccountService(AccountRepository repository,PasswordEncoder encoder,NamedParameterJdbcTemplate jdbc){this.repository=repository;this.encoder=encoder;this.jdbc=jdbc;}
 public Map<String,Object> export(UUID u){Map<String,Object> data=repository.export(u);if(data.get("user")==null||((java.util.List<?>)data.get("user")).isEmpty())throw ApiException.notFound("USER_NOT_FOUND","Usuário não encontrado.");data.put("exportedAt",java.time.Instant.now().toString());data.put("formatVersion","1.0");return data;}
 @Transactional public void delete(UUID u,String password){
  String hash=repository.passwordHash(u);if(hash==null)throw ApiException.notFound("USER_NOT_FOUND","Usuário não encontrado.");
  if(!encoder.matches(password,hash))throw ApiException.forbidden("PASSWORD_CONFIRMATION_FAILED","A senha informada não confere.");
  repository.delete(u);
 }
}
