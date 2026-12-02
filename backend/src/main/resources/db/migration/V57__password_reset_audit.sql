-- Password Reset Audit Trail
CREATE TABLE IF NOT EXISTS password_reset_audits (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    email VARCHAR(255) NOT NULL,
    ip_address VARCHAR(45),
    reason_code VARCHAR(50) NOT NULL,
    details TEXT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    INDEX idx_pra_created_at (created_at),
    INDEX idx_pra_reason (reason_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
