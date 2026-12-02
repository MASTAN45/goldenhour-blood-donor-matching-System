package com.lifelink.service;

import com.lifelink.entity.EmailDailyBudget;
import com.lifelink.entity.EmailOutbox;
import com.lifelink.entity.EmailStatus;
import com.lifelink.entity.EmailType;
import com.lifelink.repository.EmailDailyBudgetRepository;
import com.lifelink.repository.EmailOutboxRepository;
import com.lifelink.util.EmailDomainUtils;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestTemplate;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailSenderService {

    private final EmailOutboxRepository outbox;
    private final EmailDailyBudgetRepository budgetRepo;
    private final EmailTemplateService templates;

    @Value("${email.provider:log}")
    private String provider;

    @Value("${email.brevo.api-key:}")
    private String brevoApiKey;

    @Value("${email.from.email:noreply@goldenhour.local}")
    private String fromEmail;

    @Value("${email.from.name:GoldenHour}")
    private String fromName;

    @Value("${email.daily-budget:250}")
    private int dailyBudget;

    @Value("${app.base-url:http://localhost:5173}")
    private String baseUrl;

    private final RestTemplate restTemplate = new RestTemplate();

    @PostConstruct
    public void logStartupConfig() {
        boolean isBrevo = isBrevoConfigured();
        if (isBrevo) {
            String domain = extractDomain(fromEmail);
            log.info("Email sender: BREVO (key present, sender domain {})", domain);
            performBrevoStartupSelfCheck();
        } else {
            List<String> missing = getMissingVariables();
            String missingStr = missing.isEmpty() ? "EMAIL_PROVIDER" : String.join(", ", missing);
            log.info("Email sender: LOG (missing: {})", missingStr);
        }
    }

    /**
     * Startup self-check: calls GET https://api.brevo.com/v3/account with 5s timeout.
     * Logs "key valid" or refusal reason in plain words, once, without retrying or printing the key.
     */
    private void performBrevoStartupSelfCheck() {
        if (brevoApiKey == null || brevoApiKey.isBlank()) {
            return;
        }

        try {
            SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
            requestFactory.setConnectTimeout(5000);
            requestFactory.setReadTimeout(5000);
            RestTemplate checkRestTemplate = new RestTemplate(requestFactory);

            HttpHeaders headers = new HttpHeaders();
            headers.set("api-key", brevoApiKey);
            headers.setAccept(List.of(MediaType.APPLICATION_JSON));
            HttpEntity<Void> entity = new HttpEntity<>(headers);

            ResponseEntity<Map> response = checkRestTemplate.exchange(
                    "https://api.brevo.com/v3/account",
                    HttpMethod.GET,
                    entity,
                    Map.class
            );

            if (response.getStatusCode().is2xxSuccessful()) {
                log.info("key valid");
            } else {
                log.warn("refusal reason: HTTP {}", response.getStatusCode().value());
            }
        } catch (HttpStatusCodeException ex) {
            String refusal = extractPlainRefusalReason(ex);
            log.warn("refusal reason: {}", refusal);
        } catch (Exception ex) {
            String msg = ex.getMessage() != null ? ex.getMessage() : ex.getClass().getSimpleName();
            log.warn("refusal reason: {}", msg.contains("timed out") ? "connection timed out (5s)" : msg);
        }
    }

    @SuppressWarnings("unchecked")
    private String extractPlainRefusalReason(HttpStatusCodeException ex) {
        try {
            String responseBody = ex.getResponseBodyAsString();
            if (responseBody != null && !responseBody.isBlank()) {
                Map<String, Object> map = new ObjectMapper().readValue(responseBody, Map.class);
                if (map.containsKey("message")) {
                    return String.valueOf(map.get("message"));
                }
            }
        } catch (Exception ignored) {}

        if (ex.getStatusCode() == HttpStatus.UNAUTHORIZED) {
            return "unauthorized - invalid or revoked API key";
        }
        if (ex.getStatusCode() == HttpStatus.FORBIDDEN) {
            return "forbidden - account restricted or insufficient permissions";
        }
        return "HTTP " + ex.getStatusCode().value() + " " + ex.getStatusText();
    }

    public boolean isBrevoConfigured() {
        return "brevo".equalsIgnoreCase(provider)
                && brevoApiKey != null && !brevoApiKey.isBlank()
                && fromEmail != null && !fromEmail.isBlank()
                && !fromEmail.equalsIgnoreCase("noreply@goldenhour.local")
                && !fromEmail.endsWith(".local");
    }

    public List<String> getMissingVariables() {
        List<String> missing = new ArrayList<>();
        boolean keyPresent = brevoApiKey != null && !brevoApiKey.isBlank();
        boolean emailPresent = fromEmail != null && !fromEmail.isBlank()
                && !fromEmail.equalsIgnoreCase("noreply@goldenhour.local")
                && !fromEmail.endsWith(".local");

        if (!keyPresent) {
            missing.add("BREVO_API_KEY");
        }
        if (!emailPresent) {
            missing.add("MAIL_FROM_EMAIL");
        }
        if (keyPresent && emailPresent && !"brevo".equalsIgnoreCase(provider)) {
            missing.add("EMAIL_PROVIDER");
        }
        return missing;
    }

    public String extractDomain(String email) {
        if (email == null || !email.contains("@")) {
            return "unknown";
        }
        return email.substring(email.indexOf('@') + 1).trim();
    }

    /**
     * Manual processor fallback if needed by tests.
     * Note: Scheduled background processing is handled canonically by EmailOutboxProcessor.
     */
    @Transactional
    public void processPendingEmails() {
        EmailDailyBudget budget = budgetRepo.getOrCreateToday(dailyBudget);
        if (!budget.canSend()) {
            log.debug("Daily email budget exhausted ({}/{})", budget.getSentCount(), budget.getDailyLimit());
            return;
        }

        int batchSize = Math.min(10, budget.remaining());
        List<EmailOutbox> pending = outbox.findPendingEmailsOrderedByPriority(EmailStatus.PENDING);
        if (pending.isEmpty()) return;

        int sent = 0;
        for (EmailOutbox email : pending) {
            if (sent >= batchSize) break;
            if (!budget.canSend()) break;

            try {
                // Skip reserved test domains (.test, .example, .invalid, .localhost) without consuming budget
                String recipientEmail = email.getUser() != null ? email.getUser().getEmail() : null;
                if (recipientEmail != null && EmailDomainUtils.isTestDomain(recipientEmail)) {
                    email.setStatus(EmailStatus.SKIPPED);
                    email.setLastError("TEST_DOMAIN");
                    outbox.save(email);
                    log.debug("Skipped email outbox id={} to test domain {}", email.getId(), recipientEmail);
                    continue;
                }

                // Skip if user has unsubscribed (non-transactional emails only)
                if (!isTransactionalType(email.getEmailType()) &&
                    email.getUser().getEmailUnsubscribedAt() != null) {
                    email.setStatus(EmailStatus.SKIPPED);
                    email.setLastError("User unsubscribed");
                    outbox.save(email);
                    continue;
                }

                // Skip if user has email alerts disabled (for alert emails)
                if (isAlertType(email.getEmailType()) && !email.getUser().isEmailAlertsEnabled()) {
                    email.setStatus(EmailStatus.SKIPPED);
                    email.setLastError("Email alerts disabled");
                    outbox.save(email);
                    continue;
                }

                sendEmail(email);
                boolean isRealProvider = "brevo".equalsIgnoreCase(provider);
                if (isRealProvider) {
                    email.setStatus(EmailStatus.SENT);
                    budget.setSentCount(budget.getSentCount() + 1);
                } else {
                    email.setStatus(EmailStatus.LOGGED_ONLY);
                }
                email.setSentAt(LocalDateTime.now());
                email.setAttempts(email.getAttempts() + 1);
                sent++;
            } catch (Exception e) {
                email.setAttempts(email.getAttempts() + 1);
                email.setLastError(e.getMessage() != null ? e.getMessage().substring(0, Math.min(500, e.getMessage().length())) : "Unknown error");
                if (email.getAttempts() >= 5) {
                    email.setStatus(EmailStatus.FAILED);
                } else {
                    // Exponential backoff: 1min, 4min, 9min, 16min
                    int delayMinutes = email.getAttempts() * email.getAttempts();
                    email.setNextAttemptAt(LocalDateTime.now().plusMinutes(delayMinutes));
                }
                log.warn("Email send failed for outbox id={} type={}: {}", email.getId(), email.getEmailType(), e.getMessage());
            }
            outbox.save(email);
        }

        budgetRepo.save(budget);
        if (sent > 0) {
            log.info("Processed {} emails. Budget: {}/{}", sent, budget.getSentCount(), budget.getDailyLimit());
        }
    }

    private void sendEmail(EmailOutbox email) {
        String toEmail = email.getUser().getEmail();
        String toName = resolveRecipientName(email);
        Map<String, String> content = templates.render(email, baseUrl);
        String subject = content.get("subject");
        String htmlBody = content.get("html");
        String textBody = content.get("text");

        // Replace reset URL placeholder if applicable
        if (email.getEmailType() == EmailType.PASSWORD_RESET_REQUEST && email.getProviderMessageId() != null) {
            String resetUrl = email.getProviderMessageId();
            htmlBody = htmlBody.replace("{{RESET_URL}}", resetUrl);
            textBody = textBody.replace("{{RESET_URL}}", resetUrl);
            email.setProviderMessageId(null); // Clear the temporary storage
        }

        if ("log".equalsIgnoreCase(provider)) {
            log.info("[EMAIL-LOG] To: {} | Subject: {} | Type: {}", toEmail, subject, email.getEmailType());
            return;
        }

        if ("brevo".equalsIgnoreCase(provider)) {
            sendViaBrevo(toEmail, toName, subject, htmlBody, textBody, email);
        }
    }

    @SuppressWarnings("unchecked")
    private void sendViaBrevo(String toEmail, String toName, String subject,
                               String htmlBody, String textBody, EmailOutbox email) {
        if (brevoApiKey == null || brevoApiKey.isBlank()) {
            throw new RuntimeException("Brevo API key not configured");
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("api-key", brevoApiKey);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("sender", Map.of("name", fromName, "email", fromEmail));
        body.put("to", List.of(Map.of("email", toEmail, "name", toName != null ? toName : toEmail)));
        body.put("subject", subject);
        body.put("htmlContent", htmlBody);
        if (textBody != null && !textBody.isBlank()) {
            body.put("textContent", textBody);
        }

        HttpEntity<Map<String, Object>> request = new HttpEntity<>(body, headers);

        try {
            ResponseEntity<Map> response = restTemplate.postForEntity(
                    "https://api.brevo.com/v3/smtp/email", request, Map.class);

            if (response.getStatusCode().is2xxSuccessful() && response.getBody() != null) {
                Object msgId = response.getBody().get("messageId");
                if (msgId != null) {
                    email.setProviderMessageId(msgId.toString());
                }
            }
        } catch (Exception e) {
            throw new RuntimeException("Brevo API error: " + e.getMessage());
        }
    }

    private String resolveRecipientName(EmailOutbox email) {
        // We don't expose full names in email sending - just use the email prefix
        String e = email.getUser().getEmail();
        int at = e.indexOf('@');
        return at > 0 ? e.substring(0, at) : e;
    }

    private boolean isTransactionalType(EmailType type) {
        return type == EmailType.PASSWORD_RESET_REQUEST ||
               type == EmailType.PASSWORD_CHANGED ||
               type == EmailType.EMAIL_VERIFICATION;
    }

    private boolean isAlertType(EmailType type) {
        return type == EmailType.REQUEST_ALERT_CRITICAL ||
               type == EmailType.REQUEST_ALERT_URGENT ||
               type == EmailType.REQUEST_ALERT_ROUTINE;
    }

    /**
     * Get current budget status for admin dashboard.
     */
    @Transactional(readOnly = true)
    public Map<String, Object> getBudgetStatus() {
        EmailDailyBudget budget = budgetRepo.getOrCreateToday(dailyBudget);
        Map<String, Object> status = new LinkedHashMap<>();
        status.put("date", budget.getBudgetDate().toString());
        status.put("sent", budget.getSentCount());
        status.put("limit", budget.getDailyLimit());
        status.put("remaining", budget.remaining());
        status.put("reserved", budget.getReservedCount());
        status.put("provider", provider);
        status.put("providerStatus", isBrevoConfigured() ? "BREVO" : "LOG");
        status.put("senderDomain", extractDomain(fromEmail));
        status.put("missingVariables", getMissingVariables());
        status.put("percentUsed", budget.getDailyLimit() > 0
                ? Math.round((double) budget.getSentCount() / budget.getDailyLimit() * 100) : 0);
        return status;
    }
}
