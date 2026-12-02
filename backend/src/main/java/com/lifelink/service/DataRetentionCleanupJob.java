package com.lifelink.service;

import com.lifelink.entity.EmailStatus;
import com.lifelink.repository.EmailOutboxRepository;
import com.lifelink.repository.EmailVerificationTokenRepository;
import com.lifelink.repository.PasswordResetTokenRepository;
import com.lifelink.repository.RefreshTokenRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Daily retention cleanup job that purges expired security tokens
 * (refresh, password-reset, email-verification) and processed email_outbox
 * rows older than 90 days.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DataRetentionCleanupJob {

    public static final int RETENTION_DAYS = 90;
    private static final List<EmailStatus> PURGEABLE_OUTBOX_STATUSES = List.of(
            EmailStatus.SENT,
            EmailStatus.DELIVERED,
            EmailStatus.FAILED,
            EmailStatus.SKIPPED,
            EmailStatus.LOGGED_ONLY
    );

    private final RefreshTokenRepository refreshTokens;
    private final PasswordResetTokenRepository passwordResetTokens;
    private final EmailVerificationTokenRepository emailVerificationTokens;
    private final EmailOutboxRepository emailOutbox;
    private final Clock clock;

    public record PurgeSummary(
            int refreshTokensPurged,
            int passwordResetTokensPurged,
            int emailVerificationTokensPurged,
            int emailOutboxRowsPurged) {
    }

    @Scheduled(cron = "0 30 2 * * *", zone = "Asia/Kolkata")
    @Transactional
    public PurgeSummary purgeExpiredAndOldRecords() {
        LocalDateTime cutoff = LocalDateTime.now(clock).minusDays(RETENTION_DAYS);

        int deletedRefresh = refreshTokens.deleteExpiredOrRevokedBefore(cutoff);
        int deletedReset = passwordResetTokens.deleteExpiredBefore(cutoff);
        int deletedVerify = emailVerificationTokens.deleteExpiredBefore(cutoff);
        int deletedOutbox = emailOutbox.deleteByStatusInAndCreatedAtBefore(PURGEABLE_OUTBOX_STATUSES, cutoff);

        log.info("[RETENTION] Purged records older than 90 days (cutoff={}): refreshTokens={}, resetTokens={}, verifyTokens={}, outboxRows={}",
                cutoff, deletedRefresh, deletedReset, deletedVerify, deletedOutbox);

        return new PurgeSummary(deletedRefresh, deletedReset, deletedVerify, deletedOutbox);
    }
}
