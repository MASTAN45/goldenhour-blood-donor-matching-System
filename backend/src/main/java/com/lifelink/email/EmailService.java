package com.lifelink.email;

import java.util.Map;

/**
 * Email service abstraction for sending emails.
 * Implementations: BrevoEmailService (production), LogEmailService (dev/test)
 */
public interface EmailService {
    
    /**
     * Send an email.
     * @param to recipient email address
     * @param subject email subject
     * @param htmlContent HTML content
     * @param textContent plain text fallback
     * @param headers additional headers (e.g., List-Unsubscribe)
     * @param tags email tags for categorization
     * @return provider message ID if sent, null if skipped/failed
     */
    String sendEmail(
        String to,
        String subject,
        String htmlContent,
        String textContent,
        Map<String, String> headers,
        String[] tags
    ) throws EmailSendException;
    
    /**
     * Check if email address is deliverable (not a test domain)
     */
    boolean isDeliverableAddress(String email);
}
