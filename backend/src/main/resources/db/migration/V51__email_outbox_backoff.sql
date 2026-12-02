-- V51: Add next_attempt_at column to email_outbox for exponential backoff.
-- Rows with next_attempt_at > NOW() are skipped by the processor until they are ready.

ALTER TABLE email_outbox
    ADD COLUMN next_attempt_at DATETIME NULL AFTER attempts;

-- Existing PENDING rows become immediately ready (next_attempt_at = NULL means "ready now").
