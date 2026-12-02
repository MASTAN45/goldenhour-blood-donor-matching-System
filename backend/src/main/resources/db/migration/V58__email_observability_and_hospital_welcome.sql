-- V58: Email Observability and Hospital Welcome Type
-- Add indexes on email_outbox for priority polling and observability queries

ALTER TABLE email_outbox 
    ADD INDEX idx_eo_status_next (status, next_attempt_at),
    ADD INDEX idx_eo_created_at (created_at),
    ADD INDEX idx_eo_user_type (user_id, email_type);
