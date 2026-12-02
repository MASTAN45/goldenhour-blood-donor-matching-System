package com.lifelink.security;

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AdminStepUpServiceTest {

    private static class MutableClock extends Clock {
        private Instant now;
        private final ZoneId zone = ZoneId.of("Asia/Kolkata");

        MutableClock(Instant start) { this.now = start; }
        void advance(Duration d) { this.now = this.now.plus(d); }
        @Override public ZoneId getZone() { return zone; }
        @Override public Clock withZone(ZoneId z) { return this; }
        @Override public Instant instant() { return now; }
    }

    @Test
    void stepUpExpiresExactlyAfterTenMinutes() {
        MutableClock clock = new MutableClock(Instant.parse("2026-11-27T12:00:00Z"));
        AdminStepUpService service = new AdminStepUpService(clock);

        assertThat(service.isVerified(1L)).isFalse();
        assertThatThrownBy(() -> service.requireRecentStepUp(1L))
                .hasMessageContaining("STEP_UP_REQUIRED");

        service.recordStepUp(1L);
        clock.advance(Duration.ofMinutes(9).plusSeconds(59));
        assertThat(service.isVerified(1L)).isTrue();
        service.requireRecentStepUp(1L);

        clock.advance(Duration.ofSeconds(1));
        assertThat(service.isVerified(1L)).isFalse();
        assertThatThrownBy(() -> service.requireRecentStepUp(1L))
                .hasMessageContaining("STEP_UP_REQUIRED");
    }
}
