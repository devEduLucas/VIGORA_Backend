package com.fitness.fitness_api.identity.controller;
import com.fitness.fitness_api.identity.dto.ProfileDtos.DeleteAccountRequest;
import com.fitness.fitness_api.identity.service.AccountService;
import jakarta.validation.Valid;
import org.springframework.http.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.json.JsonMapper;
import java.util.UUID;
@RestController @RequestMapping("/api/v1/users/me")
public class AccountController {
 private final AccountService service;private final JsonMapper json;
 public AccountController(AccountService service,JsonMapper json){this.service=service;this.json=json;}
 @GetMapping("/export") @PreAuthorize("hasAuthority('USER_READ_SELF')")
 public ResponseEntity<byte[]> export(@AuthenticationPrincipal Jwt jwt){
  try{
   byte[] body=json.writeValueAsBytes(service.export(UUID.fromString(jwt.getSubject())));
   return ResponseEntity.ok().contentType(MediaType.APPLICATION_JSON)
    .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename("vigora-data-export.json").build().toString()).body(body);
  }catch(RuntimeException ex){throw ex;}catch(Exception ex){throw new IllegalStateException("Could not serialize the account data export.",ex);}
 }
 @DeleteMapping @ResponseStatus(HttpStatus.NO_CONTENT) @PreAuthorize("hasAuthority('USER_UPDATE_SELF')")
 public void delete(@AuthenticationPrincipal Jwt jwt,@Valid @RequestBody DeleteAccountRequest request){
  service.delete(UUID.fromString(jwt.getSubject()),request.password());
 }
}
