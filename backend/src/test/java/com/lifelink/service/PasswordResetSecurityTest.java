package com.lifelink.service;

import com.lifelink.entity.*;
import com.lifelink.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.*;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PasswordResetSecurityTest {

    @Mock private UserRepository users;
    @Mock private PasswordResetTokenRepository tokenRepo;
    @Mock private EmailVerificationTokenRepository verifyRepo;
    @Mock private EmailOutboxRepository emailOutbox;
    @Mock private RefreshTokenRepository refreshTokens;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private PasswordResetAuditRepository auditRepo;
    @Mock private EmailDailyBudgetRepository budgetRepo;

    private PasswordResetService resetService;
    private EmailVerificationService verificationService;

    private static class MutableClock extends Clock {
        private Instant current;
        private final ZoneId zone;

        MutableClock(Instant initial, ZoneId zone) {
            this.current = initial;
            this.zone = zone;
        }

        void advance(Duration d) {
            this.current = this.current.plus(d);
        }

        @Override public ZoneId getZone() { return zone; }
        @Override public Clock withZone(ZoneId z) { return new MutableClock(current, z); }
        @Override public Instant instant() { return current; }
    }

    private MutableClock fakeClock;
    private User donor;
    private Map<String, PasswordResetToken> storedByHash;
    private Map<String, EmailVerificationToken> storedVerifyByHash;

    @BeforeEach
    void setUp() {
        ZoneId ist = ZoneId.of("Asia/Kolkata");
        fakeClock = new MutableClock(LocalDateTime.of(2026, 11, 27, 12, 0, 0).atZone(ist).toInstant(), ist);
        resetService = new PasswordResetService(users, tokenRepo, emailOutbox, refreshTokens, passwordEncoder, auditRepo, budgetRepo);
        verificationService = new EmailVerificationService(users, verifyRepo, emailOutbox);
        resetService.setClock(fakeClock);
        verificationService.setClock(fakeClock);
        ReflectionTestUtils.setField(resetService, "baseUrl", "https://app.goldenhour.example");

        donor = User.builder()
                .id(42L)
                .email("priya.donor@gmail.com")
                .phone("9876543210")
                .passwordHash("oldHash")
                .role(Role.DONOR)
                .enabled(true)
                .emailVerified(false)
                .build();

        storedByHash = new HashMap<>();
        storedVerifyByHash = new HashMap<>();

        lenient().when(budgetRepo.getOrCreateToday(anyInt())).thenReturn(
                EmailDailyBudget.builder().budgetDate(LocalDate.now()).dailyLimit(250).sentCount(0).build());
        lenient().when(tokenRepo.save(any())).thenAnswer(inv -> {
            PasswordResetToken t = inv.getArgument(0);
            storedByHash.put(t.getTokenHash(), t);
            return t;
        });
        lenient().when(tokenRepo.findByTokenHash(anyString())).thenAnswer(inv ->
                Optional.ofNullable(storedByHash.get(inv.<String>getArgument(0))));
        lenient().when(verifyRepo.save(any())).thenAnswer(inv -> {
            EmailVerificationToken t = inv.getArgument(0);
            storedVerifyByHash.put(t.getTokenHash(), t);
            return t;
        });
        lenient().when(verifyRepo.findByTokenHash(anyString())).thenAnswer(inv ->
                Optional.ofNullable(storedVerifyByHash.get(inv.<String>getArgument(0))));
    }

    @Test
    void resetTokenValidOneSecondBeforeExpiryAndExpiredAtExact30Minutes() {
        when(users.findByEmailIgnoreCase("priya.donor@gmail.com")).thenReturn(Optional.of(donor));
        when(tokenRepo.findRecentByUserId(42L)).thenReturn(Collections.emptyList());
        when(tokenRepo.findByUser_IdAndUsedAtIsNullAndExpiresAtAfter(eq(42L), any())).thenReturn(Collections.emptyList());

        resetService.requestReset("priya.donor@gmail.com", "203.0.113.5");

        ArgumentCaptor<EmailOutbox> outboxCap = ArgumentCaptor.forClass(EmailOutbox.class);
        verify(emailOutbox).save(outboxCap.capture());
        String link = outboxCap.getValue().getProviderMessageId();
        assertThat(link).startsWith("https://app.goldenhour.example/reset-password#token=");
        assertThat(link).doesNotContain("?token=");
        String rawToken = link.substring(link.indexOf("#token=") + "#token=".length());
        assertThat(storedByHash.keySet()).noneMatch(k -> k.equals(rawToken));

        // 29m59s -> still valid
        fakeClock.advance(Duration.ofMinutes(29).plusSeconds(59));
        assertThat(resetService.validateToken(rawToken)).isTrue();

        // +1s -> exact 30m00s boundary -> expired
        fakeClock.advance(Duration.ofSeconds(1));
        assertThat(resetService.validateToken(rawToken)).isFalse();
        assertThatThrownBy(() -> resetService.resetPassword(rawToken, "ValidPass99!"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("expired");
    }

    @Test
    void tokenIsSingleUseCannotBeReusedAndRejectsWrongToken() {
        when(users.findByEmailIgnoreCase("priya.donor@gmail.com")).thenReturn(Optional.of(donor));
        when(passwordEncoder.encode("StrongNewPass123!")).thenReturn("encodedNew");
        when(tokenRepo.findRecentByUserId(42L)).thenReturn(Collections.emptyList());
        when(tokenRepo.findByUser_IdAndUsedAtIsNullAndExpiresAtAfter(eq(42L), any())).thenReturn(Collections.emptyList());

        resetService.requestReset("priya.donor@gmail.com", "203.0.113.5");

        ArgumentCaptor<EmailOutbox> outboxCap = ArgumentCaptor.forClass(EmailOutbox.class);
        verify(emailOutbox).save(outboxCap.capture());
        String link = outboxCap.getValue().getProviderMessageId();
        String rawToken = link.substring(link.indexOf("#token=") + "#token=".length());

        // Wrong token rejected
        assertThat(resetService.validateToken("wrong-forged-token")).isFalse();
        assertThatThrownBy(() -> resetService.resetPassword("wrong-forged-token", "StrongNewPass123!"))
                .isInstanceOf(ResponseStatusException.class);

        // Weak password rejected without consuming token
        assertThatThrownBy(() -> resetService.resetPassword(rawToken, "weakpass"))
                .isInstanceOf(ResponseStatusException.class);

        // First valid reset succeeds, revokes sessions, sends PASSWORD_CHANGED
        resetService.resetPassword(rawToken, "StrongNewPass123!");
        verify(refreshTokens).deleteByUser_Id(42L);
        verify(emailOutbox, times(1)).save(argThat(e -> e.getEmailType() == EmailType.PASSWORD_CHANGED));

        // Reuse rejected
        assertThat(resetService.validateToken(rawToken)).isFalse();
        assertThatThrownBy(() -> resetService.resetPassword(rawToken, "AnotherPass123!"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("already been used");
    }

    @Test
    void supersededTokenIsInvalidatedWhenNewTokenIssued() {
        when(users.findByEmailIgnoreCase("priya.donor@gmail.com")).thenReturn(Optional.of(donor));
        when(tokenRepo.findRecentByUserId(42L)).thenReturn(Collections.emptyList());
        when(tokenRepo.findByUser_IdAndUsedAtIsNullAndExpiresAtAfter(eq(42L), any()))
                .thenAnswer(inv -> {
                    LocalDateTime now = inv.getArgument(1);
                    return storedByHash.values().stream()
                            .filter(t -> t.getUsedAt() == null && t.getExpiresAt().isAfter(now))
                            .toList();
                });

        resetService.requestReset("priya.donor@gmail.com", "203.0.113.5");
        String firstToken = storedByHash.values().iterator().next().getTokenHash();

        ArgumentCaptor<EmailOutbox> cap = ArgumentCaptor.forClass(EmailOutbox.class);
        verify(emailOutbox, times(1)).save(cap.capture());
        String firstLink = cap.getValue().getProviderMessageId();
        String firstRaw = firstLink.substring(firstLink.indexOf("#token=") + "#token=".length());

        // Advance past 2-minute cooldown and request second token
        fakeClock.advance(Duration.ofMinutes(3));
        resetService.requestReset("priya.donor@gmail.com", "203.0.113.5");

        assertThat(storedByHash.get(firstToken).getUsedAt()).isNotNull();
        assertThat(resetService.validateToken(firstRaw)).isFalse();
        assertThatThrownBy(() -> resetService.resetPassword(firstRaw, "StrongNewPass123!"))
                .isInstanceOf(ResponseStatusException.class);
    }

    @Test
    void requestResetRejectsOverIpRateLimitAndSilentlyCapsOverAccountLimit() {
        when(tokenRepo.countAllSince(any())).thenReturn(0L);
        when(tokenRepo.countByIpSince(eq("203.0.113.99"), any())).thenReturn(10L);

        assertThatThrownBy(() -> resetService.requestReset("priya.donor@gmail.com", "203.0.113.99"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("Too many requests");

        when(tokenRepo.countByIpSince(eq("203.0.113.100"), any())).thenReturn(0L);
        when(users.findByEmailIgnoreCase("priya.donor@gmail.com")).thenReturn(Optional.of(donor));
        when(tokenRepo.countByUserIdSince(eq(42L), any())).thenReturn(3L);

        resetService.requestReset("priya.donor@gmail.com", "203.0.113.100");
        verify(emailOutbox, never()).save(any());
    }

    @Test
    void emailVerificationExpiresAtExact24HourBoundaryAndStoresHashOnly() throws Exception {
        when(users.findById(42L)).thenReturn(Optional.of(donor));
        when(emailOutbox.countSentEmailsByUserAndTypeSince(any(), any(), any())).thenReturn(0L);

        String rawVerify = verificationService.generateVerificationToken(42L);
        assertThat(rawVerify).isNotBlank();
        byte[] digest = MessageDigest.getInstance("SHA-256").digest(rawVerify.getBytes(StandardCharsets.UTF_8));
        String expectedHash = Base64.getEncoder().encodeToString(digest);
        assertThat(storedVerifyByHash).containsKey(expectedHash);

        // Advance to 23h59m59s -> valid
        fakeClock.advance(Duration.ofHours(23).plusMinutes(59).plusSeconds(59));
        // Advance 1 more second -> exact 24h00m00s -> expired
        MutableClock expiredClock = new MutableClock(fakeClock.instant().plusSeconds(1), fakeClock.getZone());
        verificationService.setClock(expiredClock);
        assertThatThrownBy(() -> verificationService.verifyEmail(rawVerify))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("expired");

        // At 23h59m59s -> succeeds once, reuse fails
        verificationService.setClock(fakeClock);
        verificationService.verifyEmail(rawVerify);
        assertThat(donor.isEmailVerified()).isTrue();
        assertThatThrownBy(() -> verificationService.verifyEmail(rawVerify))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("already used");
    }
}
