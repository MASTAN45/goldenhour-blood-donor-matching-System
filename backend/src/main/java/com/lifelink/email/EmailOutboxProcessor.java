package com.lifelink.email;

import com.lifelink.entity.*;
import com.lifelink.repository.EmailDailyBudgetRepository;
import com.lifelink.repository.EmailOutboxRepository;
import com.lifelink.service.EmailTemplateService;
import com.lifelink.util.EmailDomainUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Canonical scheduled worker that polls PENDING rows from email_outbox and dispatches them.
 * Runs every 15 seconds. Enforces daily budget via EmailDailyBudgetRepository.
 * Handles retry backoff, skips test domains cleanly without burning budget,
 * and ensures transactional emails are NEVER blocked by alert preferences or unsubscribe flags.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EmailOutboxProcessor {

    private final EmailOutboxRepository outbox;
    private final EmailDailyBudgetRepository budgetRepo;
    private final EmailSender sender;
    private final EmailTemplateService templateService;

    @Value("${email.daily-budget:250}")
    private int dailyBudget;

    @Value("${app.base-url:http://localhost:5173}")
    private String appBaseUrl;

    private volatile LocalDateTime lastRunTime;

    public LocalDateTime getLastRunTime() {
        return lastRunTime;
    }

    public boolean hasStalePendingEmails() {
        return outbox.countByStatusAndCreatedAtBefore(EmailStatus.PENDING, LocalDateTime.now().minusMinutes(5)) > 0;
    }

    public static boolean isTransactionalType(EmailType type) {
        if (type == null) return false;
        return switch (type) {
            case DONOR_WELCOME,
                 HOSPITAL_WELCOME,
                 HOSPITAL_APPROVED,
                 HOSPITAL_REJECTED,
                 HOSPITAL_SUSPENDED,
                 PASSWORD_RESET,
                 PASSWORD_RESET_REQUEST,
                 PASSWORD_CHANGED,
                 EMAIL_VERIFICATION -> true;
            default -> false;
        };
    }

    @Scheduled(fixedDelayString = "${lifelink.matching.tick-ms:15000}")
    @Transactional
    public void process() {
        lastRunTime = LocalDateTime.now();

        // Guard: check daily send budget
        EmailDailyBudget budget = budgetRepo.getOrCreateToday(dailyBudget);
        if (!budget.canSend()) {
            log.warn("[EMAIL] Daily budget exhausted ({}/{}). No emails dispatched this tick.",
                    budget.getSentCount(), budget.getDailyLimit());
            return;
        }

        List<EmailOutbox> pending = outbox.findPendingEmailsOrderedByPriority(EmailStatus.PENDING, LocalDateTime.now());
        if (pending.isEmpty()) {
            return;
        }

        log.debug("[EMAIL] Processing {} pending emails (provider={}, budget={}/{})",
                pending.size(), sender.providerName(), budget.getSentCount(), budget.getDailyLimit());

        for (EmailOutbox entry : pending) {
            if (!budget.canSend()) {
                log.warn("[EMAIL] Daily budget limit reached mid-batch at {}/{}",
                        budget.getSentCount(), budget.getDailyLimit());
                break;
            }

            User recipient = entry.getUser();
            if (recipient == null || recipient.getEmail() == null || recipient.getEmail().isBlank()) {
                entry.setStatus(EmailStatus.SKIPPED);
                entry.setLastError("No recipient email");
                outbox.save(entry);
                continue;
            }

            String targetEmail = recipient.getEmail().trim();

            // Guard: reserved test domain (.test, .example, .invalid, .localhost)
            if (EmailDomainUtils.isTestDomain(targetEmail)) {
                entry.setStatus(EmailStatus.SKIPPED);
                entry.setLastError("TEST_DOMAIN");
                outbox.save(entry);
                log.debug("[EMAIL] Skipped delivery for outbox id={} to reserved test domain {}",
                        entry.getId(), targetEmail);
                continue;
            }

            // Privacy check: only apply alert / unsubscribe filter to non-transactional emails
            if (!isTransactionalType(entry.getEmailType())) {
                if (!recipient.isEmailAlertsEnabled() || recipient.getEmailUnsubscribedAt() != null) {
                    entry.setStatus(EmailStatus.SKIPPED);
                    entry.setLastError("Alerts disabled or unsubscribed");
                    outbox.save(entry);
                    continue;
                }
            }

            Map<String, String> rendered;
            try {
                rendered = templateService.render(entry, appBaseUrl);
            } catch (Exception ex) {
                log.error("[EMAIL] Template render failed for outbox id={} type={}: {}",
                        entry.getId(), entry.getEmailType(), ex.getMessage(), ex);
                entry.setStatus(EmailStatus.FAILED);
                entry.setLastError("TEMPLATE_BUILD_ERROR: " + ex.getClass().getSimpleName() + ": " + ex.getMessage());
                entry.setNextAttemptAt(null);
                outbox.save(entry);
                continue;
            }

            try {
                String subject = rendered.getOrDefault("subject", "GoldenHour Notification");
                String htmlBody = rendered.getOrDefault("html", "<p>Notification from GoldenHour</p>");

                String messageId = sender.send(targetEmail, subject, htmlBody);

                boolean isRealProvider = "brevo".equalsIgnoreCase(sender.providerName());
                if (isRealProvider) {
                    entry.setStatus(EmailStatus.SENT);
                    budget.incrementSent();
                    budgetRepo.save(budget);
                } else {
                    entry.setStatus(EmailStatus.LOGGED_ONLY);
                }

                entry.setSentAt(LocalDateTime.now());
                entry.setNextAttemptAt(null);
                entry.setProviderMessageId(messageId);
                outbox.save(entry);

                log.info("[EMAIL] Outbox id={} type={} to={} status={} messageId={}",
                        entry.getId(), entry.getEmailType(), targetEmail, entry.getStatus(), messageId);

            } catch (EmailSendException | RuntimeException ex) {
                int newAttempts = entry.getAttempts() + 1;
                entry.setAttempts(newAttempts);
                entry.setLastError(ex.getMessage());

                if (newAttempts >= 4) {
                    entry.setStatus(EmailStatus.FAILED);
                    entry.setNextAttemptAt(null);
                    log.error("[EMAIL] Outbox id={} permanently FAILED after {} attempts to={}: {}",
                            entry.getId(), newAttempts, targetEmail, ex.getMessage());
                } else {
                    long backoffMinutes = switch (newAttempts) {
                        case 1 -> 1;
                        case 2 -> 5;
                        default -> 15;
                    };
                    entry.setNextAttemptAt(LocalDateTime.now().plusMinutes(backoffMinutes));
                    log.warn("[EMAIL] Outbox id={} send failed (attempt {}/4) to={}, next retry in {}m: {}",
                            entry.getId(), newAttempts, targetEmail, backoffMinutes, ex.getMessage());
                }
                outbox.save(entry);
            }
        }
    }
}
