package com.lifelink.entity;

import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/**
 * Individual AI request log for auditing and debugging.
 * Does NOT store user prompts or sensitive response data.
 */
@Entity
@Table(name = "ai_usage_log", indexes = {
    @Index(name = "idx_ai_usage_log_created", columnList = "createdAt"),
    @Index(name = "idx_ai_usage_log_status", columnList = "status"),
    @Index(name = "idx_ai_usage_log_request_id", columnList = "requestId")
})
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiUsageLog {
    
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String requestId;

    @Column(length = 100)
    private String model;

    private Long inputTokens;
    
    private Long outputTokens;
    
    private Long totalTokens;

    @Column(nullable = false, length = 50)
    @Builder.Default
    private String status = "SUCCESS";  // SUCCESS, FAILED, RATE_LIMITED, TIMEOUT, NO_METADATA

    @Column(length = 100)
    private String errorCategory;  // e.g., "QUOTA_EXHAUSTED", "TIMEOUT", "INVALID_REQUEST"

    private Integer httpStatus;

    @Column(nullable = false)
    @Builder.Default
    private Long durationMs = 0L;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant createdAt;
}
