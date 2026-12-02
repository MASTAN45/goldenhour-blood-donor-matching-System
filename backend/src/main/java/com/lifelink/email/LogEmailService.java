package com.lifelink.email;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Set;

/**
 * Log-only email service for dev and test environments.
 * Prints email type and masked address without sending actual emails.
 */
@Service
@ConditionalOnProperty(name = "email.provider", havingValue = "log", matchIfMissing = true)
@Slf4j
public class LogEmailService implements EmailService {
    
    private static final Set<String> NON_DELIVERABLE_DOMAINS = Set.of(
        "test", "example.com", "example.org", "localhost", "lifelink.test"
    );
    
    @Override
    public String sendEmail(
            String to,
            String subject,
            String htmlContent,
            String textContent,
            Map<String, String> headers,
            String[] tags) {
        
        if (!isDeliverableAddress(to)) {
            log.debug("[EMAIL-SKIPPED] Non-deliverable address: {}", maskEmail(to));
            return null;
        }
        
        String tagStr = tags != null && tags.length > 0 ? String.join(",", tags) : "none";
        log.info("[EMAIL-LOG] To: {} | Subject: {} | Tags: {}", 
            maskEmail(to), subject, tagStr);
        
        if (log.isDebugEnabled()) {
            log.debug("[EMAIL-LOG] HTML length: {} chars, Text length: {} chars",
                htmlContent != null ? htmlContent.length() : 0,
                textContent != null ? textContent.length() : 0);
        }
        
        return "log-" + System.currentTimeMillis();
    }
    
    @Override
    public boolean isDeliverableAddress(String email) {
        if (email == null || !email.contains("@")) {
            return false;
        }
        String domain = email.substring(email.indexOf("@") + 1).toLowerCase();
        return !NON_DELIVERABLE_DOMAINS.contains(domain);
    }
    
    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        String[] parts = email.split("@");
        if (parts[0].length() <= 2) {
            return "***@" + parts[1];
        }
        return parts[0].charAt(0) + "***@" + parts[1];
    }
}
