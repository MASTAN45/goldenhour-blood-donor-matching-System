package com.lifelink.email;

import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Dev/test email sender — logs the email instead of sending it.
 * Active when email.provider=log (the default).
 *
 * In tests, inject this directly (or mock EmailSender) to assert emails are sent.
 */
@Component
@ConditionalOnProperty(name = "email.provider", havingValue = "log", matchIfMissing = true)
@Slf4j
public class LogEmailSender implements EmailSender {

    @Override
    public String send(String to, String subject, String htmlBody) throws EmailSendException {
        log.info("[EMAIL-LOG] TO={} SUBJECT={} BODY_LENGTH={}", to, subject, htmlBody == null ? 0 : htmlBody.length());
        // Return a synthetic message ID so the outbox can store something
        return "log-" + System.currentTimeMillis();
    }

    @Override
    public String providerName() {
        return "log";
    }
}
