package com.lifelink.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;

/**
 * AI system configuration and status.
 * Single-row table containing current AI settings.
 */
@Entity
@Table(name = "ai_settings")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiSettings {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // AI Control
    @Column(nullable = false)
    @Builder.Default
    private Boolean aiEnabled = true;

    @Column(nullable = false)
    @Builder.Default
    private Boolean aiManuallyDisabled = false;

    @Column(nullable = false)
    @Builder.Default
    private Boolean faqEnabled = true;

    // Daily Limits (application-level budget)
    @Column(nullable = false)
    @Builder.Default
    private Long dailyTokenLimit = 50000L;  // Conservative default

    @Column(nullable = false)
    @Builder.Default
    private Long dailyRequestLimit = 1000L;

    // Warning Thresholds (percentage)
    @Column(nullable = false)
    @Builder.Default
    private Integer warningThreshold = 70;

    @Column(nullable = false)
    @Builder.Default
    private Integer criticalThreshold = 85;

    // Current Status
    @Column(nullable = false, length = 50)
    @Builder.Default
    private String currentStatus = "NORMAL";  // NORMAL, WARNING, CRITICAL, QUOTA_EXHAUSTED

    @Column(length = 500)
    private String lastError;

    private Instant lastErrorAt;

    private Instant lastSuccessfulRequestAt;

    private Instant quotaExhaustedAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;

    @Column(nullable = false)
    private Long updatedBy;  // Admin user ID
}
