package com.lifelink.service;

import com.lifelink.entity.Urgency;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Unit tests for ContactService.computeReachDeadline().
 * Static package-private method tested directly (same package as service).
 */
class ContactServiceTest {

    private static final LocalDateTime T = LocalDateTime.of(2025, 1, 1, 10, 0);

    // ── CRITICAL ────────────────────────────────────────────────────────────

    @Test
    void critical_windowFitsBeforeExpiry_returnsWindowDeadline() {
        // window = 60 min, expires in 2 h → deadline = T + 60 min
        LocalDateTime expiresAt = T.plusHours(2);
        LocalDateTime result = ContactService.computeReachDeadline(T, Urgency.CRITICAL, expiresAt);
        assertThat(result).isEqualTo(T.plusMinutes(60));
    }

    @Test
    void critical_expiryBeforeWindow_cappedAtExpiry() {
        // window = 60 min, expires in 30 min → deadline = T + 30 min
        LocalDateTime expiresAt = T.plusMinutes(30);
        LocalDateTime result = ContactService.computeReachDeadline(T, Urgency.CRITICAL, expiresAt);
        assertThat(result).isEqualTo(expiresAt);
    }

    @Test
    void critical_expiryExactlyAtWindow_returnsWindowDeadline() {
        // window = 60 min, expires in exactly 60 min → deadline = T + 60 min (equal → window wins)
        LocalDateTime expiresAt = T.plusMinutes(60);
        LocalDateTime result = ContactService.computeReachDeadline(T, Urgency.CRITICAL, expiresAt);
        assertThat(result).isEqualTo(T.plusMinutes(60));
    }

    // ── URGENT ──────────────────────────────────────────────────────────────

    @Test
    void urgent_windowFitsBeforeExpiry_returns180MinDeadline() {
        // window = 180 min, expires in 4 h → deadline = T + 180 min
        LocalDateTime expiresAt = T.plusHours(4);
        LocalDateTime result = ContactService.computeReachDeadline(T, Urgency.URGENT, expiresAt);
        assertThat(result).isEqualTo(T.plusMinutes(180));
    }

    @Test
    void urgent_expiryBeforeWindow_cappedAtExpiry() {
        // window = 180 min, expires in 1 h → deadline = T + 60 min
        LocalDateTime expiresAt = T.plusHours(1);
        LocalDateTime result = ContactService.computeReachDeadline(T, Urgency.URGENT, expiresAt);
        assertThat(result).isEqualTo(expiresAt);
    }

    // ── ROUTINE ─────────────────────────────────────────────────────────────

    @Test
    void routine_alwaysReturnsNull() {
        LocalDateTime result = ContactService.computeReachDeadline(T, Urgency.ROUTINE, T.plusDays(3));
        assertThat(result).isNull();
    }

    // ── NULL acceptedAt ─────────────────────────────────────────────────────

    @Test
    void nullAcceptedAt_returnsNull() {
        LocalDateTime result = ContactService.computeReachDeadline(null, Urgency.CRITICAL, T.plusHours(2));
        assertThat(result).isNull();
    }

    @Test
    void nullAcceptedAt_urgent_returnsNull() {
        LocalDateTime result = ContactService.computeReachDeadline(null, Urgency.URGENT, T.plusHours(5));
        assertThat(result).isNull();
    }
}
