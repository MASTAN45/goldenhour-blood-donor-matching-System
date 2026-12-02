package com.lifelink.security;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TurnstileServiceTest {

    @Test
    void disabledTurnstileAllowsRequestsWithoutToken() {
        TurnstileService service = new TurnstileService(false, "", (s, t, ip) -> false);
        assertThatCode(() -> service.verifyIfEnabled(null, "127.0.0.1")).doesNotThrowAnyException();
    }

    @Test
    void enabledTurnstileRejectsMissingAndInvalidTokensAndAcceptsValidToken() {
        AtomicInteger calls = new AtomicInteger();
        TurnstileService service = new TurnstileService(true, "live-secret-key", (s, token, ip) -> {
            calls.incrementAndGet();
            return "valid-cf-token".equals(token);
        });

        assertThatThrownBy(() -> service.verifyIfEnabled(null, "127.0.0.1"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("CAPTCHA");

        assertThatThrownBy(() -> service.verifyIfEnabled("bad-token", "127.0.0.1"))
                .isInstanceOf(ResponseStatusException.class)
                .hasMessageContaining("CAPTCHA");

        assertThatCode(() -> service.verifyIfEnabled("valid-cf-token", "127.0.0.1"))
                .doesNotThrowAnyException();
    }
}
