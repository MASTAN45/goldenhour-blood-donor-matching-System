package com.lifelink.email;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * Logs one line at startup to show which email provider is active.
 * Prompt 2 requirement: "Email sender: BREVO" or "Email sender: LOG (no key)"
 * Never logs the API key, even partially.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EmailStartupLogger implements ApplicationRunner {

    private final EmailSender emailSender;

    @Value("${email.provider:log}")
    private String emailProvider;

    @Value("${email.from.email:noreply@goldenhour.local}")
    private String fromEmail;

    @Value("${email.from.name:GoldenHour}")
    private String fromName;

    @Value("${app.base-url:http://localhost:5173}")
    private String appBaseUrl;

    @Value("${email.brevo.api-key:}")
    private String apiKeyPresent;   // value only used to check presence, never logged

    @Override
    public void run(ApplicationArguments args) {
        boolean isBrevo = "brevo".equalsIgnoreCase(emailProvider);
        boolean hasKey = apiKeyPresent != null && !apiKeyPresent.isBlank();

        String senderLine = isBrevo && hasKey
                ? "Email sender: BREVO"
                : isBrevo
                ? "Email sender: BREVO — WARNING: BREVO_API_KEY is not set; emails will fail"
                : "Email sender: LOG (no key — emails are only logged, not delivered)";

        // Extract only the domain from fromEmail to avoid logging PII
        String fromDomain = fromEmail.contains("@") ? fromEmail.split("@", 2)[1] : "(not set)";

        log.info("[EMAIL] {} | from-domain={} | from-name-set={} | frontend-url={}",
                senderLine,
                fromDomain,
                fromName != null && !fromName.isBlank() ? "yes" : "no",
                appBaseUrl);
    }
}
