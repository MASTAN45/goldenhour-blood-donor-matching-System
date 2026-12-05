-- V62: Store versioned consent acceptance and timestamps for donor privacy, health, and location declarations.

ALTER TABLE donor_profiles
    ADD COLUMN privacy_policy_version VARCHAR(32) NULL,
    ADD COLUMN privacy_consent_at TIMESTAMP NULL,
    ADD COLUMN health_consent_at TIMESTAMP NULL,
    ADD COLUMN location_consent_at TIMESTAMP NULL;
