package com.lifelink.email;

import com.lifelink.entity.*;
import com.lifelink.repository.BloodRequestRepository;
import com.lifelink.repository.DonorProfileRepository;
import com.lifelink.repository.EmailOutboxRepository;
import com.lifelink.service.DonationLifecycleService;
import com.lifelink.service.RequestAlertEmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

/**
 * Email scheduler worker that processes outbox queue every 10 seconds.
 * Features:
 * - Priority: CRITICAL > URGENT > ROUTINE > reminders
 * - Daily budget enforcement (default 250 emails/day)
 * - Exponential backoff (up to 5 attempts)
 * - Defers emails exceeding budget to next day
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class EmailScheduler {
    
    private final EmailOutboxRepository outboxRepo;
    private final EmailService emailService;
    private final EmailContentBuilder contentBuilder;
    private final RequestAlertEmailService alertEmails;
    private final BloodRequestRepository requests;
    private final DonorProfileRepository donorProfiles;
    private final DonationLifecycleService lifecycle;
    
    @Value("${email.daily-budget:250}")
    private int dailyBudget;
    
    private static final int MAX_ATTEMPTS = 5;
    private static final int[] BACKOFF_SECONDS = {0, 60, 300, 900, 3600}; // 0s, 1m, 5m, 15m, 1h
    
    // Decommissioned in Prompt 5J: EmailOutboxProcessor is the sole canonical worker processing email_outbox.
    // Scheduled polling here caused duplicate sends and mock/log diversion.
    @Deprecated
    public void processOutbox() {
        try {
            LocalDateTime today = LocalDate.now().atStartOfDay();
            long sentToday = outboxRepo.countSentEmailsSince(today);
            
            if (sentToday >= dailyBudget) {
                if (log.isDebugEnabled()) {
                    log.debug("Daily budget exhausted ({}/{}), deferring emails", sentToday, dailyBudget);
                }
                return;
            }
            
            int remaining = (int) (dailyBudget - sentToday);
            List<EmailOutbox> pending = outboxRepo.findPendingEmailsOrderedByPriority(EmailStatus.PENDING, LocalDateTime.now());
            
            // Filter by backoff and sort by priority
            List<EmailOutbox> ready = pending.stream()
                .filter(this::isReadyToSend)
                .sorted(Comparator
                    .comparing((EmailOutbox e) -> getPriority(e.getRequestUrgency()))
                    .thenComparing(EmailOutbox::getCreatedAt))
                .limit(remaining)
                .toList();
            
            for (EmailOutbox email : ready) {
                sendEmail(email);
            }
            
        } catch (Exception e) {
            log.error("Error processing email outbox", e);
        }
    }
    
    private boolean isReadyToSend(EmailOutbox email) {
        if (email.getAttempts() >= MAX_ATTEMPTS) {
            return false;
        }
        
        if (email.getAttempts() == 0) {
            return true; // First attempt, send immediately
        }
        
        int backoffSeconds = BACKOFF_SECONDS[Math.min(email.getAttempts(), BACKOFF_SECONDS.length - 1)];
        LocalDateTime nextAttempt = email.getCreatedAt().plusSeconds(backoffSeconds);
        return LocalDateTime.now().isAfter(nextAttempt);
    }
    
    private int getPriority(Urgency urgency) {
        if (urgency == null) return 4; // Account emails/reminders
        return switch (urgency) {
            case CRITICAL -> 1;
            case URGENT -> 2;
            case ROUTINE -> 3;
        };
    }
    
    private void sendEmail(EmailOutbox email) {
        try {
            EmailContentBuilder.EmailData data = contentBuilder.buildEmailData(email);
            
            if (data == null) {
                email.setStatus(EmailStatus.SKIPPED);
                email.setLastError("Could not build email content");
                outboxRepo.save(email);
                return;
            }
            
            String messageId = emailService.sendEmail(
                data.to(),
                data.subject(),
                data.htmlContent(),
                data.textContent(),
                data.headers(),
                data.tags()
            );
            
            if (messageId == null) {
                email.setStatus(EmailStatus.SKIPPED);
                email.setLastError("Non-deliverable address");
            } else {
                email.setStatus(EmailStatus.SENT);
                email.setProviderMessageId(messageId);
                email.setSentAt(LocalDateTime.now());
            }
            
            outboxRepo.save(email);
            log.info("Email sent: type={}, user={}, status={}", 
                email.getEmailType(), email.getUser().getId(), email.getStatus());
            
        } catch (EmailSendException e) {
            email.setAttempts(email.getAttempts() + 1);
            email.setLastError(truncate(e.getMessage(), 500));
            
            if (email.getAttempts() >= MAX_ATTEMPTS) {
                email.setStatus(EmailStatus.FAILED);
                log.error("Email failed after {} attempts: type={}, user={}, error={}", 
                    MAX_ATTEMPTS, email.getEmailType(), email.getUser().getId(), e.getMessage());
            } else {
                log.warn("Email send failed (attempt {}): type={}, user={}, error={}", 
                    email.getAttempts(), email.getEmailType(), email.getUser().getId(), e.getMessage());
            }
            
            outboxRepo.save(email);
        }
    }
    
    private String truncate(String str, int maxLen) {
        if (str == null || str.length() <= maxLen) {
            return str;
        }
        return str.substring(0, maxLen - 3) + "...";
    }
    
    /**
     * Check for requests that need expansion to compatible groups (beyond exact matches).
     * CRITICAL: 5 min, URGENT: 15 min, ROUTINE: 60 min
     */
    @Scheduled(fixedRate = 60000) // Check every minute
    @Transactional
    public void scheduleExpansionAlerts() {
        try {
            LocalDateTime now = LocalDateTime.now();
            
            List<BloodRequest> openRequests = requests.findByStatusInAndExpiresAtAfter(
                List.of(RequestStatus.OPEN, RequestStatus.PARTIALLY_FILLED), now);
            
            for (BloodRequest request : openRequests) {
                int delayMinutes = switch (request.getUrgency()) {
                    case CRITICAL -> 5;
                    case URGENT -> 15;
                    case ROUTINE -> 60;
                };
                
                LocalDateTime expansionTime = request.getCreatedAt().plusMinutes(delayMinutes);
                
                // Check if it's time to expand and we haven't already expanded
                if (now.isAfter(expansionTime)) {
                    // createExpansionAlerts is idempotent (UNIQUE constraint prevents duplicates)
                    int sent = alertEmails.createExpansionAlerts(request.getId());
                    if (sent > 0) {
                        log.info("Sent {} expansion alerts for request {}", sent, request.getId());
                    }
                }
            }
            
        } catch (Exception e) {
            log.error("Error scheduling expansion alerts", e);
        }
    }
    
    /**
     * Daily job to send cooldown reminder emails to donors who just became eligible.
     * Runs at 8 AM daily.
     */
    @Scheduled(cron = "0 0 8 * * *") // 8 AM daily
    @Transactional
    public void sendCooldownReminders() {
        try {
            LocalDate today = LocalDate.now();
            
            List<DonorProfile> profiles = donorProfiles.findAll();
            int remindersSent = 0;
            
            for (DonorProfile profile : profiles) {
                // Check if donor just became eligible today
                LocalDate nextEligible = lifecycle.calculateNextEligibleDate(profile);
                
                if (nextEligible != null && nextEligible.equals(today)) {
                    User donor = profile.getUser();
                    
                    // Check eligibility criteria
                    if (donor.isEmailVerified() && donor.isEmailAlertsEnabled() && 
                        donor.getEmailUnsubscribedAt() == null) {
                        
                        try {
                            outboxRepo.save(EmailOutbox.builder()
                                    .user(donor)
                                    .emailType(EmailType.COOLDOWN_REMINDER)
                                    .build());
                            remindersSent++;
                        } catch (Exception e) {
                            // Duplicate - already sent today
                        }
                    }
                }
            }
            
            log.info("Queued {} cooldown reminder emails", remindersSent);
            
        } catch (Exception e) {
            log.error("Error sending cooldown reminders", e);
        }
    }
}
