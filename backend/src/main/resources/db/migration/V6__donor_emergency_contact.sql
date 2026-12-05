-- V6__donor_emergency_contact.sql
-- Add emergency contact fields for donors

ALTER TABLE donor_profiles
ADD COLUMN emergency_contact_name VARCHAR(255) NULL AFTER alert_radius_km;

ALTER TABLE donor_profiles
ADD COLUMN emergency_contact_phone VARCHAR(20) NULL AFTER emergency_contact_name;

