package com.lifelink.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.Instant;
import java.time.LocalDate;

/**
 * Daily AI token usage aggregation.
 * Timezone: Asia/Kolkata for daily boundaries.
 */
@Entity
@Table(name = "ai_usage_daily", indexes = {
    @Index(name = "idx_ai_usage_daily_date", columnList = "usageDate"),
    @Index(name = "idx_ai_usage_daily_created", columnList = "createdAt")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiUsageDaily {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private LocalDate usageDate;

    @Column(nullable = false, length = 50)
    private String timezone;

    @Column(nullable = false)
    @Builder.Default
    private Long inputTokens = 0L;

    @Column(nullable = false)
    @Builder.Default
    private Long outputTokens = 0L;

    @Column(nullable = false)
    @Builder.Default
    private Long totalTokens = 0L;

    @Column(nullable = false)
    @Builder.Default
    private Long totalRequests = 0L;

    @Column(nullable = false)
    @Builder.Default
    private Long successfulRequests = 0L;

    @Column(nullable = false)
    @Builder.Default
    private Long failedRequests = 0L;

    @Column(nullable = false)
    @Builder.Default
    private Long rateLimitedRequests = 0L;

    @Column(nullable = false)
    @Builder.Default
    private Long requestsWithoutMetadata = 0L;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(nullable = false)
    private Instant updatedAt;
}
