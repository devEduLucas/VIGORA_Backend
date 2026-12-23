package com.fitness.fitness_api.identity.exception;

import com.fitness.fitness_api.shared.api.ApiException;
import jakarta.validation.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import com.fitness.fitness_api.identity.exception.IdentityExceptions.EmailAlreadyRegisteredException;
import com.fitness.fitness_api.identity.exception.IdentityExceptions.InvalidCredentialsException;
import com.fitness.fitness_api.identity.exception.IdentityExceptions.InvalidPasswordException;
import com.fitness.fitness_api.identity.exception.IdentityExceptions.InvalidRefreshTokenException;
import com.fitness.fitness_api.identity.exception.IdentityExceptions.UserNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(ApiExceptionHandler.class);

    @ExceptionHandler(RateLimitExceededException.class)
    ResponseEntity<ProblemDetail> handleRateLimitExceeded(RateLimitExceededException exception) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(
            HttpStatus.TOO_MANY_REQUESTS, exception.getMessage());
        detail.setTitle("Limite de tentativas excedido");
        detail.setProperty("code", "RATE_LIMIT_EXCEEDED");
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
            .header(HttpHeaders.RETRY_AFTER, Long.toString(exception.getRetryAfterSeconds()))
            .body(detail);
    }

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ProblemDetail> handleApiException(ApiException exception) {
        return problem(exception.getStatus(), exception.getMessage(), exception.getCode());
    }

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    ResponseEntity<ProblemDetail> handleDuplicateEmail() {
        return problem(HttpStatus.CONFLICT, "E-mail já cadastrado.", "EMAIL_ALREADY_REGISTERED");
    }

    @ExceptionHandler(InvalidCredentialsException.class)
    ResponseEntity<ProblemDetail> handleInvalidCredentials() {
        return problem(HttpStatus.UNAUTHORIZED, "E-mail ou senha inválidos.", "INVALID_CREDENTIALS");
    }

    @ExceptionHandler(InvalidRefreshTokenException.class)
    ResponseEntity<ProblemDetail> handleInvalidRefreshToken() {
        return problem(HttpStatus.UNAUTHORIZED, "Refresh token inválido ou expirado.", "INVALID_REFRESH_TOKEN");
    }

    @ExceptionHandler(InvalidPasswordException.class)
    ResponseEntity<ProblemDetail> handleInvalidPassword() {
        return problem(HttpStatus.BAD_REQUEST,
            "A senha ultrapassa o limite seguro de tamanho suportado pelo algoritmo de hash.",
            "INVALID_PASSWORD");
    }

    @ExceptionHandler(UserNotFoundException.class)
    ResponseEntity<ProblemDetail> handleUserNotFound() {
        return problem(HttpStatus.NOT_FOUND, "Usuário não encontrado.", "USER_NOT_FOUND");
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ProblemDetail> handleAccessDenied() {
        return problem(HttpStatus.FORBIDDEN,
            "Você não possui permissão para executar esta ação.", "ACCESS_DENIED");
    }

    @ExceptionHandler({
        HttpMessageNotReadableException.class,
        MethodArgumentTypeMismatchException.class,
        MissingServletRequestParameterException.class,
        ConstraintViolationException.class
    })
    ResponseEntity<ProblemDetail> handleMalformedRequest(Exception exception) {
        return problem(HttpStatus.BAD_REQUEST,
            "A requisição contém um campo, parâmetro ou formato inválido.", "INVALID_REQUEST");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ProblemDetail> handleDataIntegrityConflict(DataIntegrityViolationException exception) {
        return problem(HttpStatus.CONFLICT,
            "A operação conflita com os dados existentes ou com uma regra de integridade.",
            "DATA_INTEGRITY_CONFLICT");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<ProblemDetail> handleValidation(MethodArgumentNotValidException exception) {
        Map<String, String> errors = new LinkedHashMap<>();
        exception.getBindingResult().getFieldErrors().forEach(error ->
            errors.putIfAbsent(error.getField(), error.getDefaultMessage()));

        ProblemDetail detail = ProblemDetail.forStatusAndDetail(
            HttpStatus.BAD_REQUEST, "Um ou mais campos possuem valores inválidos.");
        detail.setTitle("Falha de validação");
        detail.setProperty("code", "VALIDATION_ERROR");
        detail.setProperty("errors", errors);
        return ResponseEntity.badRequest().body(detail);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ProblemDetail> handleUnexpected(Exception exception) {
        log.error("Unexpected error while processing an API request", exception);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR,
            "Ocorreu um erro interno. Tente novamente mais tarde.", "INTERNAL_ERROR");
    }

    private ResponseEntity<ProblemDetail> problem(HttpStatus status, String message, String code) {
        ProblemDetail detail = ProblemDetail.forStatusAndDetail(status, message);
        detail.setTitle(status.getReasonPhrase());
        detail.setProperty("code", code);
        return ResponseEntity.status(status).body(detail);
    }
}
