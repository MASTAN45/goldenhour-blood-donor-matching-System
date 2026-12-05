-- V3: Donation lifecycle and real-world rules

-- Step 1: Add WITHDRAWN to donor_responses status enum
ALTER TABLE donor_responses 
MODIFY COLUMN status ENUM('NOTIFIED', 'ACCEPTED', 'DECLINED', 'AUTO_CLOSED', 'CONFIRMED_DONATED', 'NO_SHOW', 'TIMEOUT', 'WITHDRAWN') DEFAULT 'NOTIFIED';

-- Step 2: Add active_flag generated column for unique active commitment constraint
ALTER TABLE donor_responses 
ADD COLUMN active_flag TINYINT GENERATED ALWAYS AS (CASE WHEN status = 'ACCEPTED' THEN 1 ELSE NULL END) VIRTUAL;

-- Step 3: Enforce one active commitment per donor (database-level guard)
ALTER TABLE donor_responses 
ADD UNIQUE KEY unique_active_commitment (donor_id, active_flag);

-- Step 4: Add reach_within_minutes to blood_requests
ALTER TABLE blood_requests 
ADD COLUMN reach_within_minutes INT NULL;

-- Step 5: Add hospital name normalisation generated column (using REPLACE instead of REGEXP_REPLACE)
ALTER TABLE hospitals 
ADD COLUMN name_normalised VARCHAR(255) GENERATED ALWAYS AS (
    LOWER(
        REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(
        REPLACE(REPLACE(REPLACE(REPLACE(REPLACE(
        name,
        ' ', ''), '-', ''), '_', ''), '.', ''), ',', ''),
        '(', ''), ')', ''), '[', ''), ']', ''), '{', ''),
        '}', ''), '/', ''), '\\', ''), '&', ''), '+', '')
    )
) VIRTUAL;

-- Step 6: Enforce unique normalised hospital names per city (database-level guard)
ALTER TABLE hospitals 
ADD UNIQUE KEY unique_hospital_name_per_city (city, name_normalised);

-- Step 7: Add index for cooldown queries
ALTER TABLE donor_profiles 
ADD INDEX idx_last_donation_gender (last_donation_date, gender);

-- Step 8: Add index for active commitment lookups
ALTER TABLE donor_responses 
ADD INDEX idx_donor_status (donor_id, status);
