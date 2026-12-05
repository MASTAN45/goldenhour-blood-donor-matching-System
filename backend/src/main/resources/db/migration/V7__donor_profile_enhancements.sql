-- V7: Add donor profile columns for city and quiet hours
-- PART B: Backend profile endpoints

ALTER TABLE donor_profiles 
ADD COLUMN city VARCHAR(100),
ADD COLUMN quiet_hours_start TIME,
ADD COLUMN quiet_hours_end TIME,
ADD COLUMN email_alerts_enabled BOOLEAN NOT NULL DEFAULT TRUE;

CREATE INDEX idx_donor_city ON donor_profiles(city);