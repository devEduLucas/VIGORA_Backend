package com.fitness.fitness_api.identity.controller;

import com.fitness.fitness_api.identity.dto.AuthResponse;
import com.fitness.fitness_api.identity.dto.EmailVerificationDtos.RequestVerificationRequest;
import com.fitness.fitness_api.identity.dto.EmailVerificationDtos.VerificationAccepted;
import com.fitness.fitness_api.identity.dto.EmailVerificationDtos.VerifyEmailRequest;
import com.fitness.fitness_api.identity.dto.LoginRequest;
import com.fitness.fitness_api.identity.dto.LogoutRequest;
import com.fitness.fitness_api.identity.dto.PasswordResetDtos.ForgotPasswordRequest;
import com.fitness.fitness_api.identity.dto.PasswordResetDtos.PasswordResetAccepted;
import com.fitness.fitness_api.identity.dto.PasswordResetDtos.ResetPasswordRequest;
import com.fitness.fitness_api.identity.dto.RefreshRequest;
import com.fitness.fitness_api.identity.dto.RegisterRequest;
import com.fitness.fitness_api.identity.dto.RegistrationResponse;
import com.fitness.fitness_api.identity.security.ClientAddressResolver;
import com.fitness.fitness_api.identity.service.AuthRateLimitService;
import com.fitness.fitness_api.identity.service.AuthService;
import com.fitness.fitness_api.identity.service.EmailVerificationService;
import com.fitness.fitness_api.identity.service.PasswordResetService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private static final String PASSWORD_RESET_ACCEPTED_MESSAGE =
        "Se o e-mail estiver cadastrado, enviaremos instruções para redefinir a senha.";
    private static final String EMAIL_VERIFICATION_ACCEPTED_MESSAGE =
        "Se houver uma conta pendente para este e-mail, enviaremos um novo link de verificação.";

    private final AuthService authService;
    private final AuthRateLimitService authRateLimitService;
    private final ClientAddressResolver clientAddressResolver;
    private final PasswordResetService passwordResetService;
    private final EmailVerificationService emailVerificationService;

    @PostMapping("/register")
    public ResponseEntity<RegistrationResponse> register(
            @Valid @RequestBody RegisterRequest request,
            HttpServletRequest servletRequest) {
        authRateLimitService.checkRegistrationAllowed(clientAddressResolver.resolve(servletRequest));
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request));
    }

    @PostMapping("/email/verification/request")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public VerificationAccepted requestEmailVerification(
            @Valid @RequestBody RequestVerificationRequest request,
            HttpServletRequest servletRequest) {
        String address = clientAddressResolver.resolve(servletRequest);
        authRateLimitService.checkEmailVerificationRequestAllowed(request.email(), address);
        emailVerificationService.requestVerification(request.email());
        return new VerificationAccepted(EMAIL_VERIFICATION_ACCEPTED_MESSAGE);
    }

    @PostMapping("/email/verification/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void confirmEmailVerification(
            @Valid @RequestBody VerifyEmailRequest request,
            HttpServletRequest servletRequest) {
        authRateLimitService.checkEmailVerificationCompletionAllowed(
            clientAddressResolver.resolve(servletRequest));
        emailVerificationService.verifyEmail(request);
    }

    @PostMapping("/login")
    public AuthResponse login(
            @Valid @RequestBody LoginRequest request,
            HttpServletRequest servletRequest) {
        authRateLimitService.checkLoginAllowed(request.email(), clientAddressResolver.resolve(servletRequest));
        return authService.login(request);
    }

    @PostMapping("/refresh")
    public AuthResponse refresh(
            @Valid @RequestBody RefreshRequest request,
            HttpServletRequest servletRequest) {
        authRateLimitService.checkRefreshAllowed(clientAddressResolver.resolve(servletRequest));
        return authService.refresh(request);
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody LogoutRequest request) {
        authService.logout(request.refreshToken());
    }

    @PostMapping("/password/forgot")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public PasswordResetAccepted forgotPassword(
            @Valid @RequestBody ForgotPasswordRequest request,
            HttpServletRequest servletRequest) {
        authRateLimitService.checkPasswordResetRequestAllowed(clientAddressResolver.resolve(servletRequest));
        passwordResetService.requestPasswordReset(request.email());
        return new PasswordResetAccepted(PASSWORD_RESET_ACCEPTED_MESSAGE);
    }

    @PostMapping("/password/reset")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resetPassword(
            @Valid @RequestBody ResetPasswordRequest request,
            HttpServletRequest servletRequest) {
        authRateLimitService.checkPasswordResetCompletionAllowed(clientAddressResolver.resolve(servletRequest));
        passwordResetService.resetPassword(request);
    }
}
