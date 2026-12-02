-- V53: Add hospital staff contact fields and notification settings

ALTER TABLE hospitals
    ADD COLUMN staff_name VARCHAR(255) NULL,
    ADD COLUMN staff_role VARCHAR(100) NULL,
    ADD COLUMN staff_phone VARCHAR(20) NULL,
    ADD COLUMN staff_email VARCHAR(255) NULL,
    ADD COLUMN notify_donor_accepted BOOLEAN DEFAULT TRUE,
    ADD COLUMN notify_request_filled BOOLEAN DEFAULT TRUE,
    ADD COLUMN notify_expiring_soon BOOLEAN DEFAULT TRUE,
    ADD COLUMN default_urgency VARCHAR(20) DEFAULT 'URGENT';
