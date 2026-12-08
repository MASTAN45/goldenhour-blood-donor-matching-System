package com.lifelink.service;

import com.lifelink.dto.AiAdminDtos.*;
import com.lifelink.entity.*;
import com.lifelink.repository.*;
import com.lifelink.chat.GeminiProxyClient;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.List;
import java.util.stream.Collectors;

/**
 * Admin service for AI usage monitoring and configuration.
 */
@Service
public class AiAdminService {
    private static final ZoneId INDIA_TZ = ZoneId.of("Asia/Kolkata");

    private final AiSettingsRepository settingsRepo;
    private final AiUsageDailyRepository dailyRepo;
    private final AiUsageLogRepository logRepo;
    private final AuditLogRepository auditLogRepo;
    private final UserRepository userRepo;
    private final AiUsageService aiUsageService;

    @Autowired(required = false)
    private GeminiProxyClient proxyClient;

    public AiAdminService(AiSettingsRepository settingsRepo,
                          AiUsageDailyRepository dailyRepo,
                          AiUsageLogRepository logRepo,
                          AuditLogRepository auditLogRepo,
                          UserRepository userRepo,
                          AiUsageService aiUsageService) {
        this.settingsRepo = settingsRepo;
        this.dailyRepo = dailyRepo;
        this.logRepo = logRepo;
        this.auditLogRepo = auditLogRepo;
        this.userRepo = userRepo;
        this.aiUsageService = aiUsageService;
    }

    /**
     * Get current AI status for admin dashboard.
     */
    @Transactional(readOnly = true)
    public AiStatusView getStatus() {
        AiSettings settings = settingsRepo.getSettings();
        
        boolean proxyReachable = proxyClient != null && proxyClient.isReachable();
        
        return new AiStatusView(
            settings.getAiEnabled(),
            settings.getAiManuallyDisabled(),
            settings.getFaqEnabled(),
            settings.getCurrentStatus(),
            proxyReachable,
            settings.getLastError(),
            settings.getLastErrorAt(),
            settings.getLastSuccessfulRequestAt(),
            settings.getQuotaExhaustedAt(),
            settings.getDailyTokenLimit(),
            settings.getDailyRequestLimit(),
            settings.getWarningThreshold(),
            settings.getCriticalThreshold()
        );
    }

    /**
     * Get today's usage statistics.
     */
    @Transactional(readOnly = true)
    public DailyUsageView getTodayUsage() {
        LocalDate today = LocalDate.now(INDIA_TZ);
        AiUsageDaily usage = aiUsageService.getTodayUsage();
        AiSettings settings = settingsRepo.getSettings();
        
        long remaining = aiUsageService.getRemainingTokens();
        int percentage = aiUsageService.getUsagePercentage();
        
        return new DailyUsageView(
            usage.getUsageDate() != null ? usage.getUsageDate() : today,
            usage.getInputTokens(),
            usage.getOutputTokens(),
            usage.getTotalTokens(),
            usage.getTotalRequests(),
            usage.getSuccessfulRequests(),
            usage.getFailedRequests(),
            usage.getRateLimitedRequests(),
            usage.getRequestsWithoutMetadata(),
            settings.getDailyTokenLimit(),
            remaining,
            percentage,
            settings.getCurrentStatus()
        );
    }

    /**
     * Get monthly usage summary.
     */
    @Transactional(readOnly = true)
    public MonthlyUsageView getMonthlyUsage(int year, int month) {
        LocalDate startDate = LocalDate.of(year, month, 1);
        LocalDate endDate = startDate.plusMonths(1).minusDays(1);
        
        List<AiUsageDaily> records = dailyRepo.findByUsageDateBetweenOrderByUsageDateDesc(startDate, endDate);
        
        long totalTokens = records.stream().mapToLong(AiUsageDaily::getTotalTokens).sum();
        long totalRequests = records.stream().mapToLong(AiUsageDaily::getTotalRequests).sum();
        long successful = records.stream().mapToLong(AiUsageDaily::getSuccessfulRequests).sum();
        long failed = records.stream().mapToLong(AiUsageDaily::getFailedRequests).sum();
        
        return new MonthlyUsageView(year, month, totalTokens, totalRequests, successful, failed);
    }

    /**
     * Get usage history for the last N days.
     */
    @Transactional(readOnly = true)
    public List<UsageHistoryEntry> getUsageHistory(int days) {
        LocalDate today = LocalDate.now(INDIA_TZ);
        LocalDate startDate = today.minusDays(days - 1);
        
        List<AiUsageDaily> records = dailyRepo.findByUsageDateBetweenOrderByUsageDateDesc(startDate, today);
        AiSettings settings = settingsRepo.getSettings();
        long limit = settings.getDailyTokenLimit();
        
        return records.stream()
            .map(r -> new UsageHistoryEntry(
                r.getUsageDate(),
                r.getTotalTokens(),
                r.getTotalRequests(),
                limit > 0 ? (int) ((r.getTotalTokens() * 100) / limit) : 0
            ))
            .collect(Collectors.toList());
    }

    /**
     * Update AI settings (admin only).
     */
    @Transactional
    public AiAdminActionResponse updateSettings(UpdateAiSettingsRequest req, Long adminUserId, String ipAddress) {
        AiSettings settings = settingsRepo.getSettings();
        User admin = userRepo.findById(adminUserId).orElse(null);
        
        StringBuilder changes = new StringBuilder();
        
        if (req.aiEnabled() != null && !req.aiEnabled().equals(settings.getAiEnabled())) {
            changes.append("aiEnabled: ").append(settings.getAiEnabled()).append(" → ").append(req.aiEnabled()).append("; ");
            settings.setAiEnabled(req.aiEnabled());
        }
        
        if (req.aiManuallyDisabled() != null && !req.aiManuallyDisabled().equals(settings.getAiManuallyDisabled())) {
            changes.append("aiManuallyDisabled: ").append(settings.getAiManuallyDisabled())
                .append(" → ").append(req.aiManuallyDisabled()).append("; ");
            settings.setAiManuallyDisabled(req.aiManuallyDisabled());
            
            // If manually re-enabling, clear quota exhausted status
            if (!req.aiManuallyDisabled() && "QUOTA_EXHAUSTED".equals(settings.getCurrentStatus())) {
                // Check if we're in a new day
                aiUsageService.checkAndResetDailyQuota();
            }
        }
        
        if (req.faqEnabled() != null && !req.faqEnabled().equals(settings.getFaqEnabled())) {
            changes.append("faqEnabled: ").append(settings.getFaqEnabled()).append(" → ").append(req.faqEnabled()).append("; ");
            settings.setFaqEnabled(req.faqEnabled());
        }
        
        if (req.dailyTokenLimit() != null && !req.dailyTokenLimit().equals(settings.getDailyTokenLimit())) {
            changes.append("dailyTokenLimit: ").append(settings.getDailyTokenLimit())
                .append(" → ").append(req.dailyTokenLimit()).append("; ");
            settings.setDailyTokenLimit(req.dailyTokenLimit());
        }
        
        if (req.dailyRequestLimit() != null && !req.dailyRequestLimit().equals(settings.getDailyRequestLimit())) {
            changes.append("dailyRequestLimit: ").append(settings.getDailyRequestLimit())
                .append(" → ").append(req.dailyRequestLimit()).append("; ");
            settings.setDailyRequestLimit(req.dailyRequestLimit());
        }
        
        if (req.warningThreshold() != null && !req.warningThreshold().equals(settings.getWarningThreshold())) {
            changes.append("warningThreshold: ").append(settings.getWarningThreshold())
                .append(" → ").append(req.warningThreshold()).append("; ");
            settings.setWarningThreshold(req.warningThreshold());
        }
        
        if (req.criticalThreshold() != null && !req.criticalThreshold().equals(settings.getCriticalThreshold())) {
            changes.append("criticalThreshold: ").append(settings.getCriticalThreshold())
                .append(" → ").append(req.criticalThreshold()).append("; ");
            settings.setCriticalThreshold(req.criticalThreshold());
        }
        
        if (changes.length() == 0) {
            return new AiAdminActionResponse(false, "No changes made", getStatus());
        }
        
        settings.setUpdatedBy(adminUserId);
        settingsRepo.save(settings);
        
        // Audit log
        try {
            auditLogRepo.save(AuditLog.builder()
                .actor(admin)
                .action("AI_SETTINGS_UPDATED")
                .entity("AiSettings")
                .entityId(settings.getId())
                .detailsJson("{\"changes\":\"" + changes.toString().replace("\"", "'") + "\"}")
                .ipAddress(ipAddress)
                .build());
        } catch (Exception ignored) {}
        
        return new AiAdminActionResponse(true, "Settings updated successfully", getStatus());
    }

    /**
     * Manually reset daily usage (admin emergency action).
     */
    @Transactional
    public AiAdminActionResponse resetDailyUsage(Long adminUserId, String ipAddress) {
        AiSettings settings = settingsRepo.getSettings();
        User admin = userRepo.findById(adminUserId).orElse(null);
        
        // Clear quota exhausted status
        if ("QUOTA_EXHAUSTED".equals(settings.getCurrentStatus())) {
            settings.setCurrentStatus("NORMAL");
            settings.setQuotaExhaustedAt(null);
            settingsRepo.save(settings);
        }
        
        // Create new daily usage record for today (resets counters)
        LocalDate today = LocalDate.now(INDIA_TZ);
        AiUsageDaily existing = dailyRepo.findByUsageDate(today).orElse(null);
        
        if (existing != null) {
            existing.setTotalTokens(0L);
            existing.setTotalRequests(0L);
            existing.setSuccessfulRequests(0L);
            existing.setFailedRequests(0L);
            existing.setRateLimitedRequests(0L);
            existing.setInputTokens(0L);
            existing.setOutputTokens(0L);
            existing.setRequestsWithoutMetadata(0L);
            dailyRepo.save(existing);
        }
        
        // Audit log
        try {
            auditLogRepo.save(AuditLog.builder()
                .actor(admin)
                .action("AI_DAILY_USAGE_RESET")
                .entity("AiUsageDaily")
                .entityId(existing != null ? existing.getId() : null)
                .detailsJson("{\"date\":\"" + today + "\"}")
                .ipAddress(ipAddress)
                .build());
        } catch (Exception ignored) {}
        
        return new AiAdminActionResponse(true, "Daily usage reset successfully", getStatus());
    }
}
