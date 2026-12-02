package com.lifelink.service;

import com.lifelink.entity.*;
import com.lifelink.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Base64;

@Service
@RequiredArgsConstructor
public class EmailVerificationService {

    private final UserRepository users;
    private final EmailVerificationTokenRepository tokens;
    private final EmailOutboxRepository outbox;
    private final SecureRandom secureRandom = new SecureRandom();

    private Clock clock = Clock.system(ZoneId.of("Asia/Kolkata"));

    @Autowired(required = false)
    public void setClock(Clock clock) {
        if (clock != null) {
            this.clock = clock;
        }
    }

    @Transactional
    public void sendVerificationEmail(Long userId) {
        User user = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (user.isEmailVerified()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Email already verified");
        }

        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime oneHourAgo = now.minusHours(1);
        long recentCount = outbox.countSentEmailsByUserAndTypeSince(
                userId, EmailType.EMAIL_VERIFICATION, oneHourAgo);

        if (recentCount >= 3) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many verification emails sent. Please wait before requesting another.");
        }

        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        String tokenHash = hashToken(token);

        EmailVerificationToken verificationToken = EmailVerificationToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .expiresAt(now.plusHours(24))
                .createdAt(now)
                .build();
        tokens.save(verificationToken);

        EmailOutbox email = EmailOutbox.builder()
                .user(user)
                .emailType(EmailType.EMAIL_VERIFICATION)
                .build();
        outbox.save(email);
    }

    @Transactional
    public void verifyEmail(String token) {
        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid token");
        }
        String tokenHash = hashToken(token);
        LocalDateTime now = LocalDateTime.now(clock);

        EmailVerificationToken verificationToken = tokens.findByTokenHash(tokenHash)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid token"));

        if (verificationToken.isUsed()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Token already used");
        }

        if (verificationToken.isExpired(now)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Token expired");
        }

        verificationToken.setUsedAt(now);
        tokens.save(verificationToken);

        User user = verificationToken.getUser();
        user.setEmailVerified(true);
        user.setEmailVerifiedAt(now);
        users.save(user);
    }

    @Transactional
    public String generateVerificationToken(Long userId) {
        User user = users.findById(userId).orElse(null);
        if (user == null || user.isEmailVerified()) return null;

        LocalDateTime now = LocalDateTime.now(clock);
        LocalDateTime oneHourAgo = now.minusHours(1);
        long recentCount = outbox.countSentEmailsByUserAndTypeSince(
                userId, EmailType.EMAIL_VERIFICATION, oneHourAgo);
        if (recentCount >= 3) return null;

        byte[] tokenBytes = new byte[32];
        secureRandom.nextBytes(tokenBytes);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(tokenBytes);
        String tokenHash = hashToken(token);

        tokens.save(EmailVerificationToken.builder()
                .user(user)
                .tokenHash(tokenHash)
                .expiresAt(now.plusHours(24))
                .createdAt(now)
                .build());
        return token;
    }

    private String hashToken(String token) {
        try {
            java.security.MessageDigest digest = java.security.MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(token.getBytes(java.nio.charset.StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            throw new RuntimeException("Failed to hash token", e);
        }
    }
}
