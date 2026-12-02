package com.lifelink.service;

import com.lifelink.entity.*;
import com.lifelink.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetServiceTest {

    @Mock private UserRepository users;
    @Mock private PasswordResetTokenRepository tokenRepo;
    @Mock private EmailOutboxRepository emailOutbox;
    @Mock private RefreshTokenRepository refreshTokens;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private PasswordResetAuditRepository auditRepo;
    @Mock private EmailDailyBudgetRepository budgetRepo;

    @InjectMocks
    private PasswordResetService resetService;

    private User testUser;
    private EmailDailyBudget activeBudget;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(resetService, "baseUrl", "http://localhost:5173");
        testUser = User.builder()
                .id(1L)
                .email("donor@gmail.com")
                .phone("9876543210")
                .passwordHash("old-hash")
                .role(Role.DONOR)
                .enabled(true)
                .build();

        activeBudget = EmailDailyBudget.builder()
                .budgetDate(LocalDate.now())
                .dailyLimit(250)
                .sentCount(10)
                .build();
        lenient().when(budgetRepo.getOrCreateToday(anyInt())).thenReturn(activeBudget);
    }

    @Test
    @DisplayName("requestReset generates token and queues email for valid user")
    void testRequestResetSuccess() {
        when(tokenRepo.countAllSince(any())).thenReturn(0L);
        when(tokenRepo.countByIpSince(any(), any())).thenReturn(0L);
        when(users.findByEmailIgnoreCase("donor@gmail.com")).thenReturn(Optional.of(testUser));
        when(tokenRepo.countByUserIdSince(eq(1L), any())).thenReturn(0L);
        when(tokenRepo.findRecentByUserId(1L)).thenReturn(Collections.emptyList());
        when(tokenRepo.findByUser_IdAndUsedAtIsNullAndExpiresAtAfter(eq(1L), any())).thenReturn(Collections.emptyList());

        resetService.requestReset("donor@gmail.com", "127.0.0.1");

        ArgumentCaptor<PasswordResetToken> tokenCaptor = ArgumentCaptor.forClass(PasswordResetToken.class);
        verify(tokenRepo).save(tokenCaptor.capture());
        PasswordResetToken savedToken = tokenCaptor.getValue();

        assertNotNull(savedToken.getTokenHash());
        assertEquals(testUser, savedToken.getUser());
        assertTrue(savedToken.getExpiresAt().isAfter(LocalDateTime.now()));

        ArgumentCaptor<EmailOutbox> emailCaptor = ArgumentCaptor.forClass(EmailOutbox.class);
        verify(emailOutbox).save(emailCaptor.capture());
        EmailOutbox outboxEntry = emailCaptor.getValue();

        assertEquals(EmailType.PASSWORD_RESET_REQUEST, outboxEntry.getEmailType());
        assertEquals(EmailStatus.PENDING, outboxEntry.getStatus());
        assertTrue(outboxEntry.getProviderMessageId().contains("/reset-password#token="));

        ArgumentCaptor<PasswordResetAudit> auditCaptor = ArgumentCaptor.forClass(PasswordResetAudit.class);
        verify(auditRepo).save(auditCaptor.capture());
        assertEquals("QUEUED", auditCaptor.getValue().getReasonCode());
    }

    @Test
    @DisplayName("requestReset handles padded whitespace and mixed case")
    void testRequestResetCaseAndWhitespaceInsensitive() {
        when(tokenRepo.countAllSince(any())).thenReturn(0L);
        when(tokenRepo.countByIpSince(any(), any())).thenReturn(0L);
        when(users.findByEmailIgnoreCase("donor@gmail.com")).thenReturn(Optional.of(testUser));
        when(tokenRepo.countByUserIdSince(eq(1L), any())).thenReturn(0L);
        when(tokenRepo.findRecentByUserId(1L)).thenReturn(Collections.emptyList());
        when(tokenRepo.findByUser_IdAndUsedAtIsNullAndExpiresAtAfter(eq(1L), any())).thenReturn(Collections.emptyList());

        resetService.requestReset("   DONOR@GMAIL.COM   ", "127.0.0.1");

        verify(users).findByEmailIgnoreCase("donor@gmail.com");
        verify(emailOutbox).save(any(EmailOutbox.class));

        ArgumentCaptor<PasswordResetAudit> auditCaptor = ArgumentCaptor.forClass(PasswordResetAudit.class);
        verify(auditRepo).save(auditCaptor.capture());
        assertEquals("QUEUED", auditCaptor.getValue().getReasonCode());
    }

    @Test
    @DisplayName("requestReset silently succeeds for non-existent email (prevents user enumeration) and audits NO_ACCOUNT")
    void testRequestResetNonExistentUserSilent() {
        when(tokenRepo.countAllSince(any())).thenReturn(0L);
        when(tokenRepo.countByIpSince(any(), any())).thenReturn(0L);
        when(users.findByEmailIgnoreCase("unknown@example.com")).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> resetService.requestReset("unknown@example.com", "127.0.0.1"));
        verify(tokenRepo, never()).save(any());
        verify(emailOutbox, never()).save(any());

        ArgumentCaptor<PasswordResetAudit> auditCaptor = ArgumentCaptor.forClass(PasswordResetAudit.class);
        verify(auditRepo).save(auditCaptor.capture());
        assertEquals("NO_ACCOUNT", auditCaptor.getValue().getReasonCode());
    }

    @Test
    @DisplayName("requestReset marks SKIPPED and logs TEST_DOMAIN for reserved test domains")
    void testRequestResetTestDomainSkipped() {
        User testDomainUser = User.builder()
                .id(2L)
                .email("admin@lifelink.test")
                .enabled(true)
                .build();

        when(tokenRepo.countAllSince(any())).thenReturn(0L);
        when(tokenRepo.countByIpSince(any(), any())).thenReturn(0L);
        when(users.findByEmailIgnoreCase("admin@lifelink.test")).thenReturn(Optional.of(testDomainUser));
        when(tokenRepo.countByUserIdSince(eq(2L), any())).thenReturn(0L);
        when(tokenRepo.findRecentByUserId(2L)).thenReturn(Collections.emptyList());
        when(tokenRepo.findByUser_IdAndUsedAtIsNullAndExpiresAtAfter(eq(2L), any())).thenReturn(Collections.emptyList());

        resetService.requestReset("admin@lifelink.test", "127.0.0.1");

        ArgumentCaptor<EmailOutbox> emailCaptor = ArgumentCaptor.forClass(EmailOutbox.class);
        verify(emailOutbox).save(emailCaptor.capture());
        EmailOutbox outboxEntry = emailCaptor.getValue();

        assertEquals(EmailStatus.SKIPPED, outboxEntry.getStatus());
        assertEquals("TEST_DOMAIN", outboxEntry.getLastError());

        ArgumentCaptor<PasswordResetAudit> auditCaptor = ArgumentCaptor.forClass(PasswordResetAudit.class);
        verify(auditRepo).save(auditCaptor.capture());
        assertEquals("TEST_DOMAIN", auditCaptor.getValue().getReasonCode());
    }

    @Test
    @DisplayName("requestReset audits ACCOUNT_DISABLED for disabled user")
    void testRequestResetDisabledAccount() {
        testUser.setEnabled(false);
        when(tokenRepo.countAllSince(any())).thenReturn(0L);
        when(tokenRepo.countByIpSince(any(), any())).thenReturn(0L);
        when(users.findByEmailIgnoreCase("donor@gmail.com")).thenReturn(Optional.of(testUser));

        resetService.requestReset("donor@gmail.com", "127.0.0.1");

        verify(emailOutbox, never()).save(any());
        ArgumentCaptor<PasswordResetAudit> auditCaptor = ArgumentCaptor.forClass(PasswordResetAudit.class);
        verify(auditRepo).save(auditCaptor.capture());
        assertEquals("ACCOUNT_DISABLED", auditCaptor.getValue().getReasonCode());
    }

    @Test
    @DisplayName("requestReset audits RATE_LIMITED_EMAIL when 2-minute cooldown is active")
    void testRequestResetCooldownActive() {
        when(tokenRepo.countAllSince(any())).thenReturn(0L);
        when(tokenRepo.countByIpSince(any(), any())).thenReturn(0L);
        when(users.findByEmailIgnoreCase("donor@gmail.com")).thenReturn(Optional.of(testUser));
        when(tokenRepo.countByUserIdSince(eq(1L), any())).thenReturn(1L);

        PasswordResetToken recentToken = PasswordResetToken.builder()
                .createdAt(LocalDateTime.now().minusSeconds(30))
                .build();
        when(tokenRepo.findRecentByUserId(1L)).thenReturn(List.of(recentToken));

        resetService.requestReset("donor@gmail.com", "127.0.0.1");

        verify(emailOutbox, never()).save(any());
        ArgumentCaptor<PasswordResetAudit> auditCaptor = ArgumentCaptor.forClass(PasswordResetAudit.class);
        verify(auditRepo).save(auditCaptor.capture());
        assertEquals("RATE_LIMITED_EMAIL", auditCaptor.getValue().getReasonCode());
    }

    @Test
    @DisplayName("validateToken returns true for valid, unused, unexpired token")
    void testValidateTokenValid() {
        PasswordResetToken prt = PasswordResetToken.builder()
                .user(testUser)
                .tokenHash("hash")
                .expiresAt(LocalDateTime.now().plusHours(1))
                .usedAt(null)
                .build();

        when(tokenRepo.findByTokenHash(anyString())).thenReturn(Optional.of(prt));

        assertTrue(resetService.validateToken("test-token"));
    }

    @Test
    @DisplayName("validateToken returns false for expired or used token")
    void testValidateTokenExpiredOrUsed() {
        PasswordResetToken expired = PasswordResetToken.builder()
                .user(testUser)
                .tokenHash("hash")
                .expiresAt(LocalDateTime.now().minusMinutes(5))
                .usedAt(null)
                .build();

        when(tokenRepo.findByTokenHash(anyString())).thenReturn(Optional.of(expired));
        assertFalse(resetService.validateToken("test-token"));

        PasswordResetToken used = PasswordResetToken.builder()
                .user(testUser)
                .tokenHash("hash")
                .expiresAt(LocalDateTime.now().plusHours(1))
                .usedAt(LocalDateTime.now().minusMinutes(1))
                .build();

        when(tokenRepo.findByTokenHash(anyString())).thenReturn(Optional.of(used));
        assertFalse(resetService.validateToken("test-token"));
    }

    @Test
    @DisplayName("resetPassword changes password, marks token used, and invalidates refresh tokens")
    void testResetPasswordSuccess() {
        PasswordResetToken prt = PasswordResetToken.builder()
                .id(10L)
                .user(testUser)
                .tokenHash("hash")
                .expiresAt(LocalDateTime.now().plusHours(1))
                .usedAt(null)
                .build();

        when(tokenRepo.findByTokenHash(anyString())).thenReturn(Optional.of(prt));
        when(passwordEncoder.encode("NewSecret123!")).thenReturn("new-encoded-hash");

        resetService.resetPassword("test-token", "NewSecret123!");

        assertEquals("new-encoded-hash", testUser.getPasswordHash());
        verify(users).save(testUser);
        assertNotNull(prt.getUsedAt());
        verify(tokenRepo).save(prt);
        verify(refreshTokens).deleteByUser_Id(testUser.getId());
        verify(emailOutbox).save(any());
    }

    @Test
    @DisplayName("resetPassword rejects short password")
    void testResetPasswordShortRejected() {
        PasswordResetToken prt = PasswordResetToken.builder()
                .user(testUser)
                .tokenHash("hash")
                .expiresAt(LocalDateTime.now().plusHours(1))
                .usedAt(null)
                .build();

        when(tokenRepo.findByTokenHash(anyString())).thenReturn(Optional.of(prt));

        assertThrows(ResponseStatusException.class, () ->
                resetService.resetPassword("test-token", "short"));
    }
}
