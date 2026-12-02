package com.lifelink.email;

import com.lifelink.entity.*;
import com.lifelink.repository.DonorProfileRepository;
import com.lifelink.repository.EmailOutboxRepository;
import com.lifelink.service.DonationLifecycleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

/**
 * Daily scheduler that runs at 08:00 Asia/Kolkata and queues one COOLDOWN_ENDED
 * email per donor whose cooldown expires exactly today and who has email alerts on.
 * Each donor gets at most one email per cooldown cycle (enforced by the DB UNIQUE key
 * on email_outbox). If the donor is already re-alerted for an active request they will
 * still receive this notification because it is a separate email type.
 *
 * Prompt 2 C: "COOLDOWN_ENDED (daily 08:00 Asia/Kolkata, once per donor,
 * only with email alerts on)"
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class CooldownEndedScheduler {

    private final DonorProfileRepository donorProfiles;
    private final EmailOutboxRepository outbox;
    private final DonationLifecycleService lifecycle;

    private static final ZoneId INDIA_TZ = ZoneId.of("Asia/Kolkata");

    /** Cron: every day at 08:00 IST. */
    @Scheduled(cron = "0 0 8 * * *", zone = "Asia/Kolkata")
    @Transactional
    public void notifyEligibleDonors() {
        LocalDate today = LocalDate.now(INDIA_TZ);
        List<DonorProfile> candidates = donorProfiles.findAll();

        int queued = 0;
        for (DonorProfile dp : candidates) {
            User user = dp.getUser();
            if (!user.isEmailAlertsEnabled() || user.getEmailUnsubscribedAt() != null) continue;

            // nextEligibleDate == today means cooldown ends today
            LocalDate next = lifecycle.calculateNextEligibleDate(dp);
            if (next == null || !next.equals(today)) continue;

            try {
                outbox.save(EmailOutbox.builder()
                        .user(user)
                        .emailType(EmailType.COOLDOWN_ENDED)
                        .build());
                queued++;
            } catch (Exception e) {
                // Duplicate key or other transient error — skip silently
                log.debug("[COOLDOWN_ENDED] Skipped donor {}: {}", user.getId(), e.getMessage());
            }
        }

        if (queued > 0) {
            log.info("[COOLDOWN_ENDED] Queued {} cooldown-ended emails for {}", queued, today);
        }
    }
}
