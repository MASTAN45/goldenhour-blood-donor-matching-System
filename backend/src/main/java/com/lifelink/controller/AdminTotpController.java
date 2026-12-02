package com.lifelink.controller;

import com.lifelink.dto.AdminDtos.*;
import com.lifelink.entity.AuditLog;
import com.lifelink.entity.User;
import com.lifelink.repository.AuditLogRepository;
import com.lifelink.repository.UserRepository;
import com.lifelink.security.AdminStepUpService;
import com.lifelink.security.AdminTotpService;
import com.lifelink.security.AuthUser;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/2fa")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AdminTotpController {

    private final AdminTotpService totpService;
    private final UserRepository users;
    private final AuditLogRepository auditLogs;

    private AdminStepUpService stepUpService;

    @Autowired(required = false)
    public void setStepUpService(AdminStepUpService stepUpService) {
        this.stepUpService = stepUpService;
    }

    @GetMapping("/status")
    public TotpStatusView status(@AuthenticationPrincipal AuthUser authUser) {
        User u = loadUser(authUser);
        AdminTotpService.TotpStatus status = totpService.getStatus(u);
        return new TotpStatusView(status.enabled(), status.verifiedAt(), status.remainingRecoveryCodes());
    }

    @PostMapping("/setup")
    public TotpSetupView beginSetup(@AuthenticationPrincipal AuthUser authUser, HttpServletRequest req) {
        if (stepUpService != null) {
            stepUpService.requireRecentStepUp(authUser.id());
        }
        User u = loadUser(authUser);
        if (u.isTotpEnabled()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Disable existing 2FA before generating a new secret.");
        }
        AdminTotpService.SetupPayload payload = totpService.beginSetup(u);
        recordAudit(u, "ADMIN_2FA_SETUP_STARTED", req);
        return new TotpSetupView(payload.secret(), payload.otpauthUri(), payload.issuer(), payload.account());
    }

    @PostMapping("/confirm")
    public TotpRecoveryCodesView confirmSetup(
            @AuthenticationPrincipal AuthUser authUser,
            @Valid @RequestBody TotpConfirmRequest body,
            HttpServletRequest req) {
        User u = loadUser(authUser);
        List<String> codes = totpService.confirmSetup(u, body.code());
        recordAudit(u, "ADMIN_2FA_ENROLLED", req);
        return new TotpRecoveryCodesView(true, codes);
    }

    @PostMapping("/recovery-codes/regenerate")
    public TotpRecoveryCodesView regenerateRecoveryCodes(
            @AuthenticationPrincipal AuthUser authUser,
            @Valid @RequestBody TotpConfirmRequest body,
            HttpServletRequest req) {
        if (stepUpService != null) {
            stepUpService.requireRecentStepUp(authUser.id());
        }
        User u = loadUser(authUser);
        List<String> codes = totpService.regenerateRecoveryCodes(u, body.code());
        recordAudit(u, "ADMIN_2FA_RECOVERY_REGENERATED", req);
        return new TotpRecoveryCodesView(true, codes);
    }

    @PostMapping("/disable")
    public Map<String, Object> disable(
            @AuthenticationPrincipal AuthUser authUser,
            @Valid @RequestBody TotpVerifyOrDisableRequest body,
            HttpServletRequest req) {
        if (stepUpService != null) {
            stepUpService.requireRecentStepUp(authUser.id());
        }
        User u = loadUser(authUser);
        totpService.disable(u, body.totpCode(), body.recoveryCode());
        recordAudit(u, "ADMIN_2FA_DISABLED", req);
        return Map.of("enabled", false);
    }

    private User loadUser(AuthUser authUser) {
        return users.findById(authUser.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
    }

    private void recordAudit(User u, String action, HttpServletRequest req) {
        try {
            auditLogs.save(AuditLog.builder()
                    .actor(u)
                    .action(action)
                    .entity("User")
                    .entityId(u.getId())
                    .ipAddress(req != null ? req.getRemoteAddr() : null)
                    .build());
        } catch (Exception ignored) {
        }
    }
}
