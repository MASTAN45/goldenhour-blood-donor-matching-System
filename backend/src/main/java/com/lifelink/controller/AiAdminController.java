package com.lifelink.controller;

import com.lifelink.dto.AiAdminDtos.*;
import com.lifelink.security.AuthUser;
import com.lifelink.service.AiAdminService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.YearMonth;
import java.util.List;

/**
 * Admin REST API for AI usage monitoring and configuration.
 * All endpoints require ADMIN role.
 */
@RestController
@RequestMapping("/api/v1/admin/ai")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class AiAdminController {
    
    private final AiAdminService aiAdminService;

    /**
     * GET /api/v1/admin/ai/status
     * Get current AI system status.
     */
    @GetMapping("/status")
    public ResponseEntity<AiStatusView> getStatus() {
        return ResponseEntity.ok(aiAdminService.getStatus());
    }

    /**
     * GET /api/v1/admin/ai/usage/today
     * Get today's usage statistics.
     */
    @GetMapping("/usage/today")
    public ResponseEntity<DailyUsageView> getTodayUsage() {
        return ResponseEntity.ok(aiAdminService.getTodayUsage());
    }

    /**
     * GET /api/v1/admin/ai/usage/monthly?year=2026&month=12
     * Get monthly usage summary.
     */
    @GetMapping("/usage/monthly")
    public ResponseEntity<MonthlyUsageView> getMonthlyUsage(
            @RequestParam(required = false) Integer year,
            @RequestParam(required = false) Integer month) {
        
        YearMonth now = YearMonth.now();
        int targetYear = year != null ? year : now.getYear();
        int targetMonth = month != null ? month : now.getMonthValue();
        
        return ResponseEntity.ok(aiAdminService.getMonthlyUsage(targetYear, targetMonth));
    }

    /**
     * GET /api/v1/admin/ai/usage/history?days=30
     * Get usage history for the last N days.
     */
    @GetMapping("/usage/history")
    public ResponseEntity<List<UsageHistoryEntry>> getUsageHistory(
            @RequestParam(defaultValue = "30") int days) {
        
        if (days < 1 || days > 90) {
            days = 30; // Default to 30 days if invalid
        }
        
        return ResponseEntity.ok(aiAdminService.getUsageHistory(days));
    }

    /**
     * PUT /api/v1/admin/ai/settings
     * Update AI settings.
     */
    @PutMapping("/settings")
    public ResponseEntity<AiAdminActionResponse> updateSettings(
            @Valid @RequestBody UpdateAiSettingsRequest request,
            @AuthenticationPrincipal AuthUser authUser,
            HttpServletRequest httpRequest) {
        
        String ipAddress = httpRequest.getRemoteAddr();
        AiAdminActionResponse response = aiAdminService.updateSettings(request, authUser.id(), ipAddress);
        
        return ResponseEntity.ok(response);
    }

    /**
     * POST /api/v1/admin/ai/usage/reset
     * Manually reset daily usage (emergency action).
     */
    @PostMapping("/usage/reset")
    public ResponseEntity<AiAdminActionResponse> resetDailyUsage(
            @AuthenticationPrincipal AuthUser authUser,
            HttpServletRequest httpRequest) {
        
        String ipAddress = httpRequest.getRemoteAddr();
        AiAdminActionResponse response = aiAdminService.resetDailyUsage(authUser.id(), ipAddress);
        
        return ResponseEntity.ok(response);
    }
}
