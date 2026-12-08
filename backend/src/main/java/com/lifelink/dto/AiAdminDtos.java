package com.lifelink.dto;

import java.time.Instant;
import java.time.LocalDate;

public class AiAdminDtos {

    // AI Status Overview
    public record AiStatusView(
        boolean aiEnabled,
        boolean aiManuallyDisabled,
        boolean faqEnabled,
        String currentStatus,
        boolean proxyReachable,
        String lastError,
        Instant lastErrorAt,
        Instant lastSuccessfulRequestAt,
        Instant quotaExhaustedAt,
        long dailyTokenLimit,
        long dailyRequestLimit,
        int warningThreshold,
        int criticalThreshold
    ) {}

    // Daily Usage Statistics
    public record DailyUsageView(
        LocalDate usageDate,
        long inputTokens,
        long outputTokens,
        long totalTokens,
        long totalRequests,
        long successfulRequests,
        long failedRequests,
        long rateLimitedRequests,
        long requestsWithoutMetadata,
        long dailyLimit,
        long remainingTokens,
        int usagePercentage,
        String status
    ) {}

    // Monthly Usage Summary
    public record MonthlyUsageView(
        int year,
        int month,
        long totalTokens,
        long totalRequests,
        long successfulRequests,
        long failedRequests
    ) {}

    // Update AI Settings Request
    public record UpdateAiSettingsRequest(
        Boolean aiEnabled,
        Boolean aiManuallyDisabled,
        Boolean faqEnabled,
        Long dailyTokenLimit,
        Long dailyRequestLimit,
        Integer warningThreshold,
        Integer criticalThreshold
    ) {}

    // Admin Action Response
    public record AiAdminActionResponse(
        boolean success,
        String message,
        AiStatusView status
    ) {}

    // Usage History Entry
    public record UsageHistoryEntry(
        LocalDate date,
        long totalTokens,
        long totalRequests,
        int usagePercentage
    ) {}
}
