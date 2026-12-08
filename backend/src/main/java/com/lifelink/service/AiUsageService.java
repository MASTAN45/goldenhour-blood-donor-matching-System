package com.lifelink.service;

import com.lifelink.entity.AiSettings;
import com.lifelink.entity.AiUsageDaily;
import com.lifelink.entity.AiUsageLog;
import com.lifelink.repository.AiSettingsRepository;
import com.lifelink.repository.AiUsageDailyRepository;
import com.lifelink.repository.AiUsageLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.UUID;

/**
 * AI Usage Tracking and Quota Management Service.
 * Tracks actual Gemini token usage, enforces daily limits (Asia/Kolkata timezone).
 * TiDB-safe: atomic conditional UPDATE for quota enforcement, no check-then-update.
 */
@Service
public class AiUsageService {
    private static final Logger log = LoggerFactory.getLogger(AiUsageService.class);
    private static final ZoneId INDIA_TZ = ZoneId.of("Asia/Kolkata");

    private final AiUsageDailyRepository dailyRepo;
    private final AiUsageLogRepository logRepo;
    private final AiSettingsRepository settingsRepo;

    public AiUsageService(AiUsageDailyRepository dailyRepo,
                          AiUsageLogRepository logRepo,
                          AiSettingsRepository settingsRepo) {
        this.dailyRepo = dailyRepo;
        this.logRepo = logRepo;
        this.settingsRepo = settingsRepo;
    }

    /**
     * Check if AI is currently available (not exhausted, not manually disabled).
     */
    @Transactional(readOnly = true)
    public boolean isAiAvailable() {
        AiSettings settings = settingsRepo.getSettings();
        
        // Manual disable takes precedence - never auto-reset this
        if (settings.getAiManuallyDisabled() || !settings.getAiEnabled()) {
            return false;
        }
        
        // Check quota status
        if ("QUOTA_EXHAUSTED".equals(settings.getCurrentStatus())) {
            // Auto-reset only if new day
            checkAndResetDailyQuota();
            settings = settingsRepo.getSettings();
            return !"QUOTA_EXHAUSTED".equals(settings.getCurrentStatus());
        }
        
        return true;
    }

    /**
     * Check if FAQ fallback is enabled.
     */
    @Transactional(readOnly = true)
    public boolean isFaqEnabled() {
        return settingsRepo.getSettings().getFaqEnabled();
    }

    /**
     * Reserve tokens before making a Gemini request.
     * Returns reservation ID if successful, null if quota exceeded.
     * TiDB-safe: atomic conditional UPDATE, no race conditions.
     */
    @Transactional
    public String reserveTokens(long estimatedTokens) {
        AiSettings settings = settingsRepo.getSettings();
        LocalDate today = LocalDate.now(INDIA_TZ);
        
        // Ensure today's row exists (INSERT ... ON DUPLICATE KEY UPDATE pattern)
        dailyRepo.findByUsageDate(today).orElseGet(() -> {
            AiUsageDaily newUsage = AiUsageDaily.builder()
                .usageDate(today)
                .timezone("Asia/Kolkata")
                .build();
            return dailyRepo.save(newUsage);
        });
        
        // Atomic reservation: conditional UPDATE checks limit in WHERE clause
        int updated = dailyRepo.reserveTokensAtomic(
            today, 
            estimatedTokens, 
            settings.getDailyTokenLimit(),
            settings.getDailyRequestLimit()
        );
        
        if (updated == 0) {
            // Quota exhausted - update status
            settings.setCurrentStatus("QUOTA_EXHAUSTED");
            settings.setQuotaExhaustedAt(Instant.now());
            settingsRepo.save(settings);
            
            AiUsageDaily current = dailyRepo.findByUsageDate(today).orElseThrow();
            log.warn("AI daily quota exhausted: {} / {} tokens, {} / {} requests",
                current.getTotalTokens(), settings.getDailyTokenLimit(),
                current.getTotalRequests(), settings.getDailyRequestLimit());
            return null;
        }
        
        // Success - update status based on usage
        AiUsageDaily usage = dailyRepo.findByUsageDate(today).orElseThrow();
        updateAiStatus(settings, usage);
        settingsRepo.save(settings);
        
        return UUID.randomUUID().toString().substring(0, 8);
    }

    /**
     * Record actual token usage after Gemini response.
     * Reconciles with actual usageMetadata.
     */
    @Transactional
    public void recordUsage(String requestId, String model, 
                           Long inputTokens, Long outputTokens, Long totalTokens,
                           String status, String errorCategory, Integer httpStatus, long durationMs) {
        LocalDate today = LocalDate.now(INDIA_TZ);
        
        // Get today's usage
        AiUsageDaily usage = dailyRepo.findByUsageDate(today).orElseGet(() -> {
            AiUsageDaily newUsage = AiUsageDaily.builder()
                .usageDate(today)
                .timezone("Asia/Kolkata")
                .build();
            return dailyRepo.save(newUsage);
        });
        
        // Log individual request
        AiUsageLog logEntry = AiUsageLog.builder()
            .requestId(requestId)
            .model(model)
            .inputTokens(inputTokens)
            .outputTokens(outputTokens)
            .totalTokens(totalTokens)
            .status(status)
            .errorCategory(errorCategory)
            .httpStatus(httpStatus)
            .durationMs(durationMs)
            .build();
        logRepo.save(logEntry);
        
        // Update daily aggregation with actual metadata
        if ("SUCCESS".equals(status)) {
            usage.setSuccessfulRequests(usage.getSuccessfulRequests() + 1);
            
            if (inputTokens != null && outputTokens != null) {
                usage.setInputTokens(usage.getInputTokens() + inputTokens);
                usage.setOutputTokens(usage.getOutputTokens() + outputTokens);
                // Reconcile: total_tokens now reflects actual usage
                usage.setTotalTokens(usage.getInputTokens() + usage.getOutputTokens());
            } else {
                // No metadata - keep estimated reservation count
                usage.setRequestsWithoutMetadata(usage.getRequestsWithoutMetadata() + 1);
            }
        } else if ("RATE_LIMITED".equals(status)) {
            usage.setRateLimitedRequests(usage.getRateLimitedRequests() + 1);
            usage.setFailedRequests(usage.getFailedRequests() + 1);
        } else {
            usage.setFailedRequests(usage.getFailedRequests() + 1);
        }
        
        dailyRepo.save(usage);
        
        // Update AI settings status and last request tracking
        AiSettings settings = settingsRepo.getSettings();
        if ("SUCCESS".equals(status)) {
            settings.setLastSuccessfulRequestAt(Instant.now());
            settings.setLastError(null);
            settings.setLastErrorAt(null);
        } else {
            settings.setLastError(errorCategory != null ? errorCategory : status);
            settings.setLastErrorAt(Instant.now());
        }
        
        updateAiStatus(settings, usage);
        settingsRepo.save(settings);
    }

    /**
     * Update AI status based on current usage percentage.
     */
    private void updateAiStatus(AiSettings settings, AiUsageDaily usage) {
        long limit = settings.getDailyTokenLimit();
        long used = usage.getTotalTokens();
        int usagePercent = limit > 0 ? (int) ((used * 100) / limit) : 0;
        
        if (usagePercent >= 100) {
            settings.setCurrentStatus("QUOTA_EXHAUSTED");
            settings.setQuotaExhaustedAt(Instant.now());
        } else if (usagePercent >= settings.getCriticalThreshold()) {
            settings.setCurrentStatus("CRITICAL");
        } else if (usagePercent >= settings.getWarningThreshold()) {
            settings.setCurrentStatus("WARNING");
        } else {
            settings.setCurrentStatus("NORMAL");
        }
    }

    /**
     * Auto-reset daily quota if new day arrived (Asia/Kolkata).
     * NEVER resets ai_manually_disabled flag - only QUOTA_EXHAUSTED status.
     */
    @Transactional
    public void checkAndResetDailyQuota() {
        AiSettings settings = settingsRepo.getSettings();
        
        if (!"QUOTA_EXHAUSTED".equals(settings.getCurrentStatus())) {
            return;
        }
        
        Instant exhaustedAt = settings.getQuotaExhaustedAt();
        if (exhaustedAt == null) {
            return;
        }
        
        // Convert to Kolkata timezone
        LocalDate exhaustedDate = exhaustedAt.atZone(INDIA_TZ).toLocalDate();
        LocalDate today = LocalDate.now(INDIA_TZ);
        
        // Reset only if new day AND not manually disabled
        if (exhaustedDate.isBefore(today) && !settings.getAiManuallyDisabled()) {
            settings.setCurrentStatus("NORMAL");
            settings.setQuotaExhaustedAt(null);
            settingsRepo.save(settings);
            
            log.info("AI quota auto-reset for new day: {}", today);
        }
    }

    @Transactional(readOnly = true)
    public AiUsageDaily getTodayUsage() {
        LocalDate today = LocalDate.now(INDIA_TZ);
        return dailyRepo.findByUsageDate(today).orElseGet(() -> 
            AiUsageDaily.builder().usageDate(today).timezone("Asia/Kolkata").build()
        );
    }

    @Transactional(readOnly = true)
    public AiSettings getSettings() {
        return settingsRepo.getSettings();
    }

    @Transactional(readOnly = true)
    public long getRemainingTokens() {
        AiSettings settings = settingsRepo.getSettings();
        AiUsageDaily today = getTodayUsage();
        return Math.max(0, settings.getDailyTokenLimit() - today.getTotalTokens());
    }

    @Transactional(readOnly = true)
    public int getUsagePercentage() {
        AiSettings settings = settingsRepo.getSettings();
        AiUsageDaily today = getTodayUsage();
        
        if (settings.getDailyTokenLimit() == 0) {
            return 0;
        }
        
        return (int) ((today.getTotalTokens() * 100) / settings.getDailyTokenLimit());
    }
}