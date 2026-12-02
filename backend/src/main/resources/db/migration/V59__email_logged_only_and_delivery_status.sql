-- V59: Add LOGGED_ONLY and DELIVERED to email_outbox.status enum, and convert legacy log- entries
ALTER TABLE email_outbox
  MODIFY COLUMN status ENUM('PENDING', 'SENT', 'DELIVERED', 'FAILED', 'SKIPPED', 'LOGGED_ONLY') NOT NULL DEFAULT 'PENDING';

UPDATE email_outbox 
  SET status = 'LOGGED_ONLY' 
  WHERE provider_message_id LIKE 'log-%' AND status = 'SENT';
