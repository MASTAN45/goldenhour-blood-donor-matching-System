-- V64: AI Usage Tracking and Quota Management
-- TiDB-safe migration: one DDL per statement, no STORED generated columns, no AFTER positioning

-- AI Usage Daily Aggregation (timezone: Asia/Kolkata)
CREATE TABLE IF NOT EXISTS ai_usage_daily (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    usage_date DATE NOT NULL UNIQUE,
    timezone VARCHAR(50) NOT NULL DEFAULT 'Asia/Kolkata',
    input_tokens BIGINT NOT NULL DEFAULT 0,
    output_tokens BIGINT NOT NULL DEFAULT 0,
    total_tokens BIGINT NOT NULL DEFAULT 0,
    total_requests BIGINT NOT NULL DEFAULT 0,
    successful_requests BIGINT NOT NULL DEFAULT 0,
    failed_requests BIGINT NOT NULL DEFAULT 0,
    rate_limited_requests BIGINT NOT NULL DEFAULT 0,
    requests_without_metadata BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    INDEX idx_ai_usage_daily_date (usage_date),
    INDEX idx_ai_usage_daily_created (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- AI Usage Log (individual request tracking, no PII)
CREATE TABLE IF NOT EXISTS ai_usage_log (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    request_id VARCHAR(64) NOT NULL,
    model VARCHAR(100),
    input_tokens BIGINT,
    output_tokens BIGINT,
    total_tokens BIGINT,
    status VARCHAR(50) NOT NULL DEFAULT 'SUCCESS',
    error_category VARCHAR(100),
    http_status INT,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    INDEX idx_ai_usage_log_created (created_at),
    INDEX idx_ai_usage_log_status (status),
    INDEX idx_ai_usage_log_request_id (request_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- AI Settings (single-row configuration table)
CREATE TABLE IF NOT EXISTS ai_settings (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    ai_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    ai_manually_disabled BOOLEAN NOT NULL DEFAULT FALSE,
    faq_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    daily_token_limit BIGINT NOT NULL DEFAULT 50000,
    daily_request_limit BIGINT NOT NULL DEFAULT 1000,
    warning_threshold INT NOT NULL DEFAULT 70,
    critical_threshold INT NOT NULL DEFAULT 85,
    current_status VARCHAR(50) NOT NULL DEFAULT 'NORMAL',
    last_error VARCHAR(500),
    last_error_at TIMESTAMP(6),
    last_successful_request_at TIMESTAMP(6),
    quota_exhausted_at TIMESTAMP(6),
    updated_at TIMESTAMP(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6) ON UPDATE CURRENT_TIMESTAMP(6),
    updated_by BIGINT NOT NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Seed default AI settings (idempotent: only insert if no row exists)
INSERT INTO ai_settings (
    ai_enabled,
    ai_manually_disabled,
    faq_enabled,
    daily_token_limit,
    daily_request_limit,
    warning_threshold,
    critical_threshold,
    current_status,
    updated_by
)
SELECT 
    TRUE,
    FALSE,
    TRUE,
    50000,
    1000,
    70,
    85,
    'NORMAL',
    1
FROM DUAL
WHERE NOT EXISTS (SELECT 1 FROM ai_settings LIMIT 1);