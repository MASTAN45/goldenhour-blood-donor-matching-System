package com.lifelink.controller;

import com.lifelink.dto.AuthDtos.*;
import com.lifelink.security.AuthUser;
import com.lifelink.security.TurnstileService;
import com.lifelink.service.AuthService;
import com.lifelink.service.EmailVerificationService;
import com.lifelink.service.PasswordResetService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService auth;
    private final EmailVerificationService emailVerification;
    private final PasswordResetService passwordResetService;
    private TurnstileService turnstileService;

    @Autowired(required = false)
    public void setTurnstileService(TurnstileService turnstileService) {
        this.turnstileService = turnstileService;
    }

    private void checkTurnstile(HttpServletRequest request) {
        if (turnstileService != null && request != null) {
            turnstileService.verifyIfEnabled(request.getHeader("X-Turnstile-Token"), request.getRemoteAddr());
        }
    }

    @PreAuthorize("permitAll()")
    @PostMapping("/register/donor")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse registerDonor(@Valid @RequestBody RegisterDonorRequest body, HttpServletRequest request) {
        checkTurnstile(request);
        return auth.registerDonor(body);
    }

    @PreAuthorize("permitAll()")
    @PostMapping("/register/hospital")
    @ResponseStatus(HttpStatus.CREATED)
    public AuthResponse registerHospital(@Valid @RequestBody RegisterHospitalRequest body, HttpServletRequest request) {
        checkTurnstile(request);
        return auth.registerHospital(body);
    }

    @PreAuthorize("permitAll()")
    @PostMapping("/login")
    public AuthResponse login(@Valid @RequestBody LoginRequest body, HttpServletRequest request) {
        checkTurnstile(request);
        return auth.login(body, request.getRemoteAddr());
    }

    @PreAuthorize("permitAll()")
    @PostMapping("/refresh")
    public AuthResponse refresh(@Valid @RequestBody RefreshRequest body) {
        return auth.refresh(body.refreshToken());
    }

    @PreAuthorize("permitAll()")
    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@Valid @RequestBody RefreshRequest body) {
        auth.logout(body.refreshToken());
    }

    @PreAuthorize("isAuthenticated()")
    @PostMapping("/email/send-verification")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void sendVerificationEmail(@AuthenticationPrincipal AuthUser user) {
        if (user == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authentication required");
        }
        emailVerification.sendVerificationEmail(user.id());
    }

    @PreAuthorize("permitAll()")
    @PostMapping("/email/verify")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void verifyEmail(@Valid @RequestBody VerifyEmailRequest body) {
        emailVerification.verifyEmail(body.token());
    }

    @PreAuthorize("permitAll()")
    @PostMapping({"/password/forgot", "/forgot-password"})
    public ResponseEntity<Void> forgotPassword(@Valid @RequestBody(required = false) ForgotPasswordRequest body, HttpServletRequest request) {
        checkTurnstile(request);
        String email = (body != null && body.email() != null) ? body.email().trim() : "";
        if (email.isBlank()) {
            return ResponseEntity.accepted().build();
        }
        passwordResetService.requestReset(email, request.getRemoteAddr());
        return ResponseEntity.accepted().build();
    }

    @PreAuthorize("permitAll()")
    @PostMapping("/password/validate-token")
    public ResponseEntity<Map<String, Boolean>> validateResetToken(@Valid @RequestBody ValidateTokenRequest body) {
        String token = (body != null && body.token() != null) ? body.token().trim() : "";
        boolean valid = passwordResetService.validateToken(token);
        return ResponseEntity.ok(Map.of("valid", valid));
    }

    @PreAuthorize("permitAll()")
    @PostMapping("/password/reset")
    public ResponseEntity<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest body) {
        passwordResetService.resetPassword(body.token().trim(), body.newPassword());
        return ResponseEntity.ok().build();
    }

    public record VerifyEmailRequest(@NotBlank String token) {}
    public record ForgotPasswordRequest(@NotBlank @Email String email) {}
    public record ValidateTokenRequest(@NotBlank String token) {}
    public record ResetPasswordRequest(
        @NotBlank String token,
        @NotBlank @Size(min = 8, max = 64) String newPassword
    ) {}
}
