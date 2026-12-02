-- V7: Add donor profile columns for city and quiet hours
-- PART B: Backend profile endpoints

ALTER TABLE donor_profiles 
ADD COLUMN city VARCHAR(100) AFTER longitude,
ADD COLUMN quiet_hours_start TIME AFTER emergency_contact_phone,
ADD COLUMN quiet_hours_end TIME AFTER quiet_hours_start,
ADD COLUMN email_alerts_enabled BOOLEAN NOT NULL DEFAULT TRUE AFTER alert_radius_km;

CREATE INDEX idx_donor_city ON donor_profiles(city);