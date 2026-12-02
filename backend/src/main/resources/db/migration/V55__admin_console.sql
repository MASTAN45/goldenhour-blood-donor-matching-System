-- V55: Admin Console extensions: last_login_at on users, admin_notes on hospitals and donor_profiles
ALTER TABLE users
    ADD COLUMN last_login_at TIMESTAMP NULL;

ALTER TABLE hospitals
    ADD COLUMN admin_notes TEXT NULL;

ALTER TABLE donor_profiles
    ADD COLUMN admin_notes TEXT NULL;
