-- V63: Add Admin TOTP 2FA columns on users and single-use recovery codes table

ALTER TABLE users
    ADD COLUMN totp_secret_enc VARCHAR(512) NULL AFTER last_login_at,
    ADD COLUMN totp_enabled TINYINT(1) NOT NULL DEFAULT 0 AFTER totp_secret_enc,
    ADD COLUMN totp_verified_at TIMESTAMP NULL AFTER totp_enabled,
    ADD COLUMN totp_last_used_step BIGINT NULL AFTER totp_verified_at;

CREATE TABLE admin_recovery_codes (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    user_id BIGINT NOT NULL,
    code_hash VARCHAR(64) NOT NULL,
    used_at TIMESTAMP NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_admin_recovery_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    INDEX idx_admin_recovery_user (user_id, used_at),
    UNIQUE KEY uk_admin_recovery_hash (user_id, code_hash)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
