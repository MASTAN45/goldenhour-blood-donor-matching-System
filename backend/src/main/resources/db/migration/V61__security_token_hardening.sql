-- V61: Harden refresh tokens (SHA-256 hash + family rotation/reuse detection)
--      and ensure password_reset_tokens.ip_address exists cleanly across all DB histories.

ALTER TABLE refresh_tokens
    ADD COLUMN token_hash VARCHAR(64) NULL AFTER user_id,
    ADD COLUMN family_id VARCHAR(36) NULL AFTER token_hash,
    ADD COLUMN used_at TIMESTAMP NULL AFTER expires_at,
    ADD COLUMN revoked_at TIMESTAMP NULL AFTER used_at,
    ADD COLUMN replaced_by_hash VARCHAR(64) NULL AFTER revoked_at;

UPDATE refresh_tokens
SET token_hash = SHA2(token, 256),
    family_id = UUID()
WHERE token_hash IS NULL;

ALTER TABLE refresh_tokens
    MODIFY COLUMN token_hash VARCHAR(64) NOT NULL,
    MODIFY COLUMN family_id VARCHAR(36) NOT NULL,
    DROP COLUMN token,
    ADD UNIQUE KEY uk_refresh_token_hash (token_hash),
    ADD INDEX idx_refresh_family (family_id);

SET @has_prt_ip := (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'password_reset_tokens'
      AND column_name = 'ip_address'
);
SET @sql_add_prt_ip := IF(
    @has_prt_ip = 0,
    'ALTER TABLE password_reset_tokens ADD COLUMN ip_address VARCHAR(45) NULL AFTER used_at',
    'SELECT 1'
);
PREPARE stmt_add_prt_ip FROM @sql_add_prt_ip;
EXECUTE stmt_add_prt_ip;
DEALLOCATE PREPARE stmt_add_prt_ip;
