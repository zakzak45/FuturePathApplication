package com.futurepath.controller;

import com.futurepath.dto.AuthResponseDTO;
import com.futurepath.dto.ForgotPasswordRequestDTO;
import com.futurepath.dto.LoginRequestDTO;
import com.futurepath.dto.EmailVerificationRequestDTO;
import com.futurepath.dto.RegistrationRequestDTO;
import com.futurepath.dto.ResendVerificationRequestDTO;
import com.futurepath.dto.ResetPasswordRequestDTO;
import com.futurepath.exception.ApiException;
import com.futurepath.exception.AccountAccessException;
import com.futurepath.security.AuthenticatedUser;
import com.futurepath.service.AuthService;
import com.futurepath.service.EmailVerificationService;
import com.futurepath.service.PasswordResetService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final PasswordResetService passwordResetService;
    private final EmailVerificationService emailVerificationService;

    @PostMapping("/login")
    public ResponseEntity<AuthResponseDTO> login(@Valid @RequestBody LoginRequestDTO credentials) {
        return ResponseEntity.ok(authService.login(credentials));
    }

    @PostMapping("/register")
    public ResponseEntity<AuthResponseDTO> register(@Valid @RequestBody RegistrationRequestDTO request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(authService.registerStudent(request));
    }

    @PostMapping("/forgot-password")
    public ResponseEntity<Map<String, String>> forgotPassword(
            @Valid @RequestBody ForgotPasswordRequestDTO request) {
        passwordResetService.requestPasswordReset(request.getEmail());
        return ResponseEntity.ok(Map.of(
                "message", "If an account exists for that email, we sent a password reset link."));
    }

    @PostMapping("/reset-password")
    public ResponseEntity<Map<String, String>> resetPassword(
            @Valid @RequestBody ResetPasswordRequestDTO request) {
        passwordResetService.resetPassword(request.getToken(), request.getNewPassword());
        return ResponseEntity.ok(Map.of(
                "message", "Your password has been reset. You can now sign in."));
    }

    @PostMapping("/verify-email")
    public ResponseEntity<Map<String, String>> verifyEmail(
            @Valid @RequestBody EmailVerificationRequestDTO request) {
        emailVerificationService.verifyEmail(request.getToken());
        return ResponseEntity.ok(Map.of(
                "message", "Your email address is verified. You can now sign in."));
    }

    @PostMapping("/resend-verification")
    public ResponseEntity<Map<String, String>> resendVerification(
            @Valid @RequestBody ResendVerificationRequestDTO request) {
        String developmentVerificationUrl = emailVerificationService.resendVerification(request.getEmail());
        Map<String, String> response = new java.util.HashMap<>();
        response.put("message",
                "If an unverified account exists for that email, we sent a new verification link.");
        if (developmentVerificationUrl != null) {
            response.put("developmentVerificationUrl", developmentVerificationUrl);
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "MISSING_TOKEN",
                    "A Bearer token is required to sign out.");
        }
        authService.logout(authorization.substring("Bearer ".length()).trim());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/admin/login")
    public ResponseEntity<AuthResponseDTO> adminLogin(@Valid @RequestBody LoginRequestDTO credentials) {
        AuthResponseDTO response = authService.login(credentials);
        if (!"ADMIN".equals(response.getRole())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ADMIN_ACCESS_REQUIRED",
                    "This is a student account. An administrator account is required.");
        }
        return ResponseEntity.ok(response);
    }

    @GetMapping("/2fa/status")
    public ResponseEntity<?> twoFactorStatus() {
        AuthenticatedUser principal = currentPrincipal();
        return ResponseEntity.ok(Map.of("enabled", authService.isTwoFactorEnabled(principal.userId())));
    }

    @PostMapping("/2fa/setup")
    public ResponseEntity<?> setupTwoFactor() {
        AuthenticatedUser principal = currentPrincipal();
        AuthService.TwoFactorSetup setup = authService.setupTwoFactor(principal.userId());
        return ResponseEntity.ok(Map.of(
                "secret", setup.secret(),
                "otpAuthUri", setup.otpAuthUri()));
    }

    @PostMapping("/2fa/verify")
    public ResponseEntity<?> verifyTwoFactor(@RequestBody(required = false) Map<String, String> body) {
        AuthenticatedUser principal = currentPrincipal();
        String code = body == null ? null : body.get("code");
        authService.verifyAndEnableTwoFactor(principal.userId(), code);
        return ResponseEntity.ok(Map.of("enabled", true));
    }

    @PostMapping("/2fa/disable")
    public ResponseEntity<?> disableTwoFactor(@RequestBody(required = false) Map<String, String> body) {
        AuthenticatedUser principal = currentPrincipal();
        String code = body == null ? null : body.get("code");
        authService.disableTwoFactor(principal.userId(), code);
        return ResponseEntity.ok(Map.of("enabled", false));
    }

    private AuthenticatedUser currentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof AuthenticatedUser)) {
            throw new AccountAccessException("Authentication is required.");
        }
        return (AuthenticatedUser) authentication.getPrincipal();
    }
}
