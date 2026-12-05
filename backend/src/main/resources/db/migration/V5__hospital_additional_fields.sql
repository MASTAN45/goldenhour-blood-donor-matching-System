-- V5__hospital_additional_fields.sql
-- Add additional hospital fields for registration (PROMPT 3 B)
-- V3 already adds name_normalised, so V5 only adds type, is_24x7, blood_bank_phone

ALTER TABLE hospitals
ADD COLUMN type ENUM('GOVERNMENT', 'PRIVATE', 'TRUST', 'BLOOD_BANK') NULL AFTER name;

ALTER TABLE hospitals
ADD COLUMN is_24x7 BOOLEAN DEFAULT FALSE AFTER emergency_contact;

ALTER TABLE hospitals
ADD COLUMN blood_bank_phone VARCHAR(20) NULL AFTER is_24x7;


