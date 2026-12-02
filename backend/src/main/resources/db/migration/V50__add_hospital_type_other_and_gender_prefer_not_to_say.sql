-- V50: Extend ENUM columns to add OTHER and PREFER_NOT_TO_SAY values.
-- MySQL requires listing ALL existing values when using MODIFY COLUMN on ENUM.
-- We must expand the ENUM to include the new values while keeping it nullable,
-- update any existing NULLs, and then apply final nullability and defaults.

-- 1. Expand hospitals.type enum to include 'OTHER' (keep nullable)
ALTER TABLE hospitals
  MODIFY COLUMN type ENUM('GOVERNMENT','PRIVATE','TRUST','BLOOD_BANK','OTHER') NULL;

-- 2. Update any NULL values to 'OTHER'
UPDATE hospitals SET type = 'OTHER' WHERE type IS NULL;

-- 3. Set default to 'OTHER'
ALTER TABLE hospitals
  MODIFY COLUMN type ENUM('GOVERNMENT','PRIVATE','TRUST','BLOOD_BANK','OTHER') DEFAULT 'OTHER';

-- 4. Expand donor_profiles.gender enum to include 'PREFER_NOT_TO_SAY' (keep nullable)
ALTER TABLE donor_profiles
  MODIFY COLUMN gender ENUM('MALE','FEMALE','OTHER','PREFER_NOT_TO_SAY') NULL;

-- 5. Update any NULL values to 'PREFER_NOT_TO_SAY'
UPDATE donor_profiles SET gender = 'PREFER_NOT_TO_SAY' WHERE gender IS NULL;

-- 6. Make gender NOT NULL with DEFAULT 'PREFER_NOT_TO_SAY'
ALTER TABLE donor_profiles
  MODIFY COLUMN gender ENUM('MALE','FEMALE','OTHER','PREFER_NOT_TO_SAY') NOT NULL DEFAULT 'PREFER_NOT_TO_SAY';
