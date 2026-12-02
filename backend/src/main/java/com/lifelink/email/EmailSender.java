package com.lifelink.email;

/**
 * Strategy interface for sending transactional emails.
 * Implementations: {@link LogEmailSender} (dev/test), {@link BrevoEmailSender} (production).
 */
public interface EmailSender {

    /**
     * Send a single email message.
     *
     * @param to       Recipient email address
     * @param subject  Email subject line
     * @param htmlBody HTML body of the email (no patient name, no phone numbers)
     * @return Provider message ID (e.g. Brevo message ID), or null if not available
     * @throws EmailSendException if sending fails — the caller logs and marks as FAILED
     */
    String send(String to, String subject, String htmlBody) throws EmailSendException;

    /** Returns the provider name for logging: "log" or "brevo". */
    String providerName();
}
