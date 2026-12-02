package com.lifelink.service;

import com.lifelink.entity.*;
import com.lifelink.integration.AbstractIntegrationTest;
import com.lifelink.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.support.TransactionTemplate;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.HexFormat;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class DataRetentionCleanupJobTest extends AbstractIntegrationTest {

    @Autowired private RefreshTokenRepository refreshTokens;
    @Autowired private PasswordResetTokenRepository passwordResetTokens;
    @Autowired private EmailVerificationTokenRepository emailVerificationTokens;
    @Autowired private EmailOutboxRepository emailOutbox;
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TransactionTemplate txTemplate;

    private String sha256(String input) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }

    @Test
    void purgesExpiredTokensAndProcessedOutboxRowsOlderThan90DaysWhilePreservingRecentOnes() throws Exception {
        dbCleaner.clean();

        User u = users.save(User.builder()
                .email("retention@gmail.com")
                .phone("9876540001")
                .passwordHash(encoder.encode("StrongPass!123"))
                .role(Role.DONOR)
                .build());

        Clock fixedClock = Clock.fixed(Instant.parse("2026-11-28T10:00:00Z"), ZoneId.of("Asia/Kolkata"));
        LocalDateTime now = LocalDateTime.now(fixedClock);
        LocalDateTime old91Days = now.minusDays(91);
        LocalDateTime recent89Days = now.minusDays(89);

        RefreshToken oldRefresh = refreshTokens.save(RefreshToken.builder()
                .user(u)
                .tokenHash(sha256("old-refresh-" + UUID.randomUUID()))
                .familyId(UUID.randomUUID().toString())
                .expiresAt(old91Days)
                .build());
        RefreshToken recentRefresh = refreshTokens.save(RefreshToken.builder()
                .user(u)
                .tokenHash(sha256("recent-refresh-" + UUID.randomUUID()))
                .familyId(UUID.randomUUID().toString())
                .expiresAt(recent89Days)
                .build());

        PasswordResetToken oldReset = passwordResetTokens.save(PasswordResetToken.builder()
                .user(u)
                .tokenHash(sha256("old-reset-" + UUID.randomUUID()))
                .expiresAt(old91Days)
                .build());
        PasswordResetToken recentReset = passwordResetTokens.save(PasswordResetToken.builder()
                .user(u)
                .tokenHash(sha256("recent-reset-" + UUID.randomUUID()))
                .expiresAt(now.plusMinutes(20))
                .build());

        EmailVerificationToken oldVerify = emailVerificationTokens.save(EmailVerificationToken.builder()
                .user(u)
                .tokenHash(sha256("old-verify-" + UUID.randomUUID()))
                .expiresAt(old91Days)
                .build());
        EmailVerificationToken recentVerify = emailVerificationTokens.save(EmailVerificationToken.builder()
                .user(u)
                .tokenHash(sha256("recent-verify-" + UUID.randomUUID()))
                .expiresAt(now.plusHours(12))
                .build());

        EmailOutbox oldSentOutbox = emailOutbox.save(EmailOutbox.builder()
                .user(u)
                .emailType(EmailType.DONOR_WELCOME)
                .status(EmailStatus.SENT)
                .build());
        jdbc.update("UPDATE email_outbox SET created_at = ? WHERE id = ?", old91Days, oldSentOutbox.getId());

        EmailOutbox recentSentOutbox = emailOutbox.save(EmailOutbox.builder()
                .user(u)
                .emailType(EmailType.PASSWORD_CHANGED)
                .status(EmailStatus.SENT)
                .build());
        jdbc.update("UPDATE email_outbox SET created_at = ? WHERE id = ?", recent89Days, recentSentOutbox.getId());

        EmailOutbox oldPendingOutbox = emailOutbox.save(EmailOutbox.builder()
                .user(u)
                .emailType(EmailType.EMAIL_VERIFICATION)
                .status(EmailStatus.PENDING)
                .build());
        jdbc.update("UPDATE email_outbox SET created_at = ? WHERE id = ?", old91Days, oldPendingOutbox.getId());

        DataRetentionCleanupJob job = new DataRetentionCleanupJob(
                refreshTokens, passwordResetTokens, emailVerificationTokens, emailOutbox, fixedClock);

        DataRetentionCleanupJob.PurgeSummary summary = txTemplate.execute(
                status -> job.purgeExpiredAndOldRecords());

        assertThat(summary.refreshTokensPurged()).isEqualTo(1);
        assertThat(summary.passwordResetTokensPurged()).isEqualTo(1);
        assertThat(summary.emailVerificationTokensPurged()).isEqualTo(1);
        assertThat(summary.emailOutboxRowsPurged()).isEqualTo(1);

        assertThat(refreshTokens.findById(oldRefresh.getId())).isEmpty();
        assertThat(refreshTokens.findById(recentRefresh.getId())).isPresent();
        assertThat(passwordResetTokens.findById(oldReset.getId())).isEmpty();
        assertThat(passwordResetTokens.findById(recentReset.getId())).isPresent();
        assertThat(emailVerificationTokens.findById(oldVerify.getId())).isEmpty();
        assertThat(emailVerificationTokens.findById(recentVerify.getId())).isPresent();
        assertThat(emailOutbox.findById(oldSentOutbox.getId())).isEmpty();
        assertThat(emailOutbox.findById(recentSentOutbox.getId())).isPresent();
        assertThat(emailOutbox.findById(oldPendingOutbox.getId())).isPresent();
    }
}
