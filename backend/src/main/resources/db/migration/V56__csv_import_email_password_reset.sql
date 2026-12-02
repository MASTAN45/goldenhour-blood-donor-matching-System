-- CSV Import Preview/Staging tables
CREATE TABLE IF NOT EXISTS csv_import_jobs (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    admin_user_id BIGINT NOT NULL,
    target_type VARCHAR(20) NOT NULL COMMENT 'HOSPITALS or DONORS',
    original_filename VARCHAR(255),
    total_rows INT NOT NULL DEFAULT 0,
    valid_rows INT NOT NULL DEFAULT 0,
    warning_rows INT NOT NULL DEFAULT 0,
    error_rows INT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'PREVIEW' COMMENT 'PREVIEW, COMMITTED, CANCELLED',
    options_json TEXT COMMENT 'JSON with import options like skipDuplicates, defaultCity etc',
    committed_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (admin_user_id) REFERENCES users(id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS csv_import_rows (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    job_id BIGINT NOT NULL,
    `row_number` INT NOT NULL,
    raw_json TEXT NOT NULL COMMENT 'Original CSV row as JSON',
    status VARCHAR(10) NOT NULL DEFAULT 'VALID' COMMENT 'VALID, WARNING, ERROR',
    messages TEXT COMMENT 'Validation messages JSON array',
    entity_id BIGINT COMMENT 'Created entity ID after commit',
    FOREIGN KEY (job_id) REFERENCES csv_import_jobs(id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Email daily budget tracking
CREATE TABLE IF NOT EXISTS email_daily_budget (
    budget_date DATE PRIMARY KEY,
    sent_count INT NOT NULL DEFAULT 0,
    daily_limit INT NOT NULL DEFAULT 250,
    reserved_count INT NOT NULL DEFAULT 0,
    last_updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Password reset tokens
CREATE TABLE IF NOT EXISTS password_reset_tokens (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(255) NOT NULL,
    expires_at DATETIME NOT NULL,
    used_at DATETIME,
    ip_address VARCHAR(45),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_prt_token_hash (token_hash),
    INDEX idx_prt_user_expires (user_id, expires_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- Add HOSPITAL_SUSPENDED and PASSWORD_RESET_REQUEST and PASSWORD_CHANGED to email_type if needed
-- (MySQL ENUMs are flexible with Hibernate @Enumerated(STRING))
