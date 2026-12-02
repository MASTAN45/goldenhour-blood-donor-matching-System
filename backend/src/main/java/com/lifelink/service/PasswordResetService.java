package com.lifelink.service;

import com.lifelink.entity.*;
import com.lifelink.repository.*;
import com.lifelink.util.EmailDomainUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Slf4j
public class PasswordResetService {

    private final UserRepository users;
    private final PasswordResetTokenRepository tokenRepo;
    private final EmailOutboxRepository emailOutbox;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final PasswordResetAuditRepository auditRepo;
    private final EmailDailyBudgetRepository budgetRepo;

    private Clock clock = Clock.system(ZoneId.of("Asia/Kolkata"));

    @Value("${email.daily-budget:250}")
    private int dailyBudget = 250;

    @Value("${app.base-url:http://localhost:5173}")
    private String baseUrl;

    public static final int TOKEN_EXPIRY_MINUTES = 30;
    private static final int MAX_REQUESTS_PER_EMAIL_PER_HOUR = 3;
    private static final int MIN_COOLDOWN_SECONDS = 120;
    private static final int MAX_REQUESTS_PER_IP_PER_HOUR = 10;
    private static final int MAX_GLOBAL_PER_DAY = 40;

    private final SecureRandom secureRandom = new SecureRandom();

    @Autowired(required = false)
    public void setClock(Clock clock) {
        if (clock != null) {
            this.clock = clock;
        }
    }

    /**
     * Request a password reset. Always returns success to prevent user enumeration.
     */
    @Transactional
    public void requestReset(String email, String ipAddress) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (email == null) {
            recordAudit("", ipAddress, "NO_ACCOUNT", "Null email supplied", now);
            return;
        }

        String trimmedEmail = email.trim();
        String normalizedEmail = trimmedEmail.toLowerCase(Locale.ROOT);

        LocalDateTime oneHourAgo = now.minusHours(1);
        LocalDateTime oneDayAgo = now.minusDays(1);

        long globalToday = tokenRepo.countAllSince(oneDayAgo);
        if (globalToday >= MAX_GLOBAL_PER_DAY) {
            log.warn("Global password reset daily limit reached");
            recordAudit(normalizedEmail, ipAddress, "DAILY_CAP", "Global daily limit reached (40/day)", now);
            return;
        }

        if (ipAddress != null && !ipAddress.isBlank()) {
            long ipCount = tokenRepo.countByIpSince(ipAddress, oneHourAgo);
            if (ipCount >= MAX_REQUESTS_PER_IP_PER_HOUR) {
                recordAudit(normalizedEmail, ipAddress, "RATE_LIMITED_IP", "IP rate limit exceeded", now);
                throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                        "Too many requests. Please wait and try again.");
            }
        }

        var userOpt = users.findByEmailIgnoreCase(normalizedEmail);
        if (userOpt.isEmpty()) {
            log.debug("Password reset requested for non-existent email");
            recordAudit(normalizedEmail, ipAddress, "NO_ACCOUNT", "Account does not exist", now);
            return;
        }

        User user = userOpt.get();
        if (!user.isEnabled()) {
            log.debug("Password reset requested for disabled account");
            recordAudit(normalizedEmail, ipAddress, "ACCOUNT_DISABLED", "User account is disabled", now);
            return;
        }

        long userCount = tokenRepo.countByUserIdSince(user.getId(), oneHourAgo);
        if (userCount >= MAX_REQUESTS_PER_EMAIL_PER_HOUR) {
            log.debug("Per-user rate limit exceeded for user {}", user.getId());
            recordAudit(normalizedEmail, ipAddress, "RATE_LIMITED_EMAIL", "Per-email rate limit exceeded (3/hr)", now);
            return;
        }

        var recentTokens = tokenRepo.findRecentByUserId(user.getId());
        if (!recentTokens.isEmpty()) {
            LocalDateTime lastCreated = recentTokens.get(0).getCreatedAt();
            if (lastCreated.plusSeconds(MIN_COOLDOWN_SECONDS).isAfter(now)) {
                log.debug("Password reset cooldown active for user {}", user.getId());
                recordAudit(normalizedEmail, ipAddress, "RATE_LIMITED_EMAIL", "2-minute cooldown active", now);
                return;
            }
        }

        if (budgetRepo != null) {
            EmailDailyBudget budget = budgetRepo.getOrCreateToday(dailyBudget);
            if (!budget.canSend()) {
                log.warn("Daily email budget exhausted, cannot queue password reset email");
                recordAudit(normalizedEmail, ipAddress, "BUDGET_EXHAUSTED", "Daily email budget exhausted", now);
                return;
            }
        }

        var existingTokens = tokenRepo.findByUser_IdAndUsedAtIsNullAndExpiresAtAfter(user.getId(), now);
        for (PasswordResetToken existing : existingTokens) {
            existing.setUsedAt(now);
            tokenRepo.save(existing);
        }

        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        String tokenHash = hashToken(rawToken);

        PasswordResetToken prt = PasswordResetToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .expiresAt(now.plusMinutes(TOKEN_EXPIRY_MINUTES))
                .ipAddress(ipAddress)
                .createdAt(now)
                .build();
        tokenRepo.save(prt);

        // Security rule: pass reset token strictly via URL fragment (#token=), never query param or log
        String resetUrl = baseUrl + "/reset-password#token=" + rawToken;
        boolean isTest = EmailDomainUtils.isTestDomain(user.getEmail());

        if (isTest) {
            saveOrUpdateOutbox(user, EmailType.PASSWORD_RESET_REQUEST, EmailStatus.SKIPPED, "TEST_DOMAIN", resetUrl, now);
            recordAudit(normalizedEmail, ipAddress, "TEST_DOMAIN", "Reserved test domain - delivery skipped", now);
            log.info("Password reset token created for user id={}, delivery skipped (test domain)", user.getId());
        } else {
            saveOrUpdateOutbox(user, EmailType.PASSWORD_RESET_REQUEST, EmailStatus.PENDING, null, resetUrl, now);
            recordAudit(normalizedEmail, ipAddress, "QUEUED", "Password reset email queued successfully", now);
            log.info("Password reset token created and email queued for user id={}", user.getId());
        }
    }

    private void recordAudit(String email, String ip, String reasonCode, String details, LocalDateTime now) {
        if (auditRepo != null) {
            try {
                auditRepo.save(PasswordResetAudit.builder()
                        .email(email != null ? email : "")
                        .ipAddress(ip)
                        .reasonCode(reasonCode)
                        .details(details)
                        .createdAt(now)
                        .build());
            } catch (Exception e) {
                log.error("Failed to record password reset audit: {}", e.getMessage());
            }
        }
    }

    private void saveOrUpdateOutbox(User user, EmailType type, EmailStatus status, String lastError,
                                    String resetUrl, LocalDateTime now) {
        List<EmailOutbox> existing = emailOutbox.findByUser_IdAndEmailType(user.getId(), type);
        EmailOutbox entry;
        if (!existing.isEmpty()) {
            entry = existing.get(0);
            entry.setStatus(status);
            entry.setAttempts(0);
            entry.setLastError(lastError);
            entry.setNextAttemptAt(null);
            entry.setSentAt(null);
            entry.setProviderMessageId(resetUrl);
            entry.setCreatedAt(now);
        } else {
            entry = EmailOutbox.builder()
                    .user(user)
                    .emailType(type)
                    .status(status)
                    .lastError(lastError)
                    .providerMessageId(resetUrl)
                    .createdAt(now)
                    .build();
        }
        emailOutbox.save(entry);
    }

    @Transactional
    public void sendResetEmail(String email) {
        requestReset(email, null);
    }

    @Transactional(readOnly = true)
    public boolean validateToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) return false;
        String hash = hashToken(rawToken);
        var tokenOpt = tokenRepo.findByTokenHash(hash);
        if (tokenOpt.isEmpty()) return false;
        PasswordResetToken prt = tokenOpt.get();
        return !prt.isUsed() && !prt.isExpired(LocalDateTime.now(clock));
    }

    @Transactional
    public void resetPassword(String rawToken, String newPassword) {
        if (rawToken == null || rawToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid token");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        String hash = hashToken(rawToken);
        PasswordResetToken prt = tokenRepo.findByTokenHash(hash)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid or expired token"));

        if (prt.isUsed()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This reset link has already been used");
        }
        if (prt.isExpired(now)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "This reset link has expired");
        }

        User user = prt.getUser();
        String passwordIssue = RegistrationRules.validatePasswordIssues(newPassword, user.getEmail());
        if (passwordIssue != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, passwordIssue);
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        users.save(user);

        prt.setUsedAt(now);
        tokenRepo.save(prt);

        // Revoke all refresh tokens (force re-login across all sessions)
        refreshTokens.deleteByUser_Id(user.getId());

        try {
            emailOutbox.save(EmailOutbox.builder()
                    .user(user)
                    .emailType(EmailType.PASSWORD_CHANGED)
                    .build());
        } catch (Exception ignored) {}

        log.info("Password reset completed for user id={}", user.getId());
    }

    private String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }
}
