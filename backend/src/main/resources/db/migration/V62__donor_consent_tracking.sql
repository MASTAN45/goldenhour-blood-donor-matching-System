-- V62: Store versioned consent acceptance and timestamps for donor privacy, health, and location declarations.

ALTER TABLE donor_profiles
    ADD COLUMN privacy_policy_version VARCHAR(32) NULL AFTER location_consent,
    ADD COLUMN privacy_consent_at TIMESTAMP NULL AFTER privacy_policy_version,
    ADD COLUMN health_consent_at TIMESTAMP NULL AFTER privacy_consent_at,
    ADD COLUMN location_consent_at TIMESTAMP NULL AFTER health_consent_at;
