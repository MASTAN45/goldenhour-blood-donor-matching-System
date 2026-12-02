package com.lifelink.security;

import com.lifelink.exception.RateLimitExceededException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Progressive exponential login slowdown (never permanent lockout) tracked per account email and client IP.
 * Admin login attempts use a stricter failure threshold.
 */
@Service
public class LoginThrottleService {
    private static final int MAX_ENTRIES = 20_000;
    private static final int NORMAL_FREE_ATTEMPTS = 4;
    private static final int ADMIN_FREE_ATTEMPTS = 2;
    private static final long MAX_COOLDOWN_SECONDS = 300;
    private static final long STALE_RESET_SECONDS = 1800;

    private record AttemptState(int failures, Instant lastFailureAt, Instant blockedUntil) {}

    private final Map<String, AttemptState> accountAttempts = new ConcurrentHashMap<>();
    private final Map<String, AttemptState> ipAttempts = new ConcurrentHashMap<>();
    private final Clock clock;

    @Autowired
    public LoginThrottleService(Clock clock) {
        this.clock = clock != null ? clock : Clock.system(ZoneId.of("Asia/Kolkata"));
    }

    public LoginThrottleService() {
        this(Clock.system(ZoneId.of("Asia/Kolkata")));
    }

    public void checkAllowed(String email, String ipAddress) {
        Instant now = clock.instant();
        checkBucket(accountAttempts, normalizeKey(email), now);
        checkBucket(ipAttempts, normalizeIp(ipAddress), now);
    }

    public void recordFailure(String email, String ipAddress, boolean isAdminTarget) {
        Instant now = clock.instant();
        if (accountAttempts.size() > MAX_ENTRIES) accountAttempts.clear();
        if (ipAttempts.size() > MAX_ENTRIES) ipAttempts.clear();

        int freeAttempts = isAdminTarget ? ADMIN_FREE_ATTEMPTS : NORMAL_FREE_ATTEMPTS;
        bumpBucket(accountAttempts, normalizeKey(email), now, freeAttempts);
        bumpBucket(ipAttempts, normalizeIp(ipAddress), now, NORMAL_FREE_ATTEMPTS);
    }

    public void recordSuccess(String email, String ipAddress) {
        if (email != null) accountAttempts.remove(normalizeKey(email));
        if (ipAddress != null) ipAttempts.remove(normalizeIp(ipAddress));
    }

    public void clearAll() {
        accountAttempts.clear();
        ipAttempts.clear();
    }

    private void checkBucket(Map<String, AttemptState> map, String key, Instant now) {
        if (key == null) return;
        AttemptState st = map.get(key);
        if (st == null) return;
        if (st.lastFailureAt().plusSeconds(STALE_RESET_SECONDS).isBefore(now)) {
            map.remove(key);
            return;
        }
        if (st.blockedUntil() != null && st.blockedUntil().isAfter(now)) {
            long waitSec = Math.max(1L, st.blockedUntil().getEpochSecond() - now.getEpochSecond()
                    + (st.blockedUntil().getNano() > now.getNano() ? 1L : 0L));
            throw new RateLimitExceededException(waitSec,
                    "Too many failed login attempts. Please wait " + waitSec + " seconds and try again.");
        }
    }

    private void bumpBucket(Map<String, AttemptState> map, String key, Instant now, int freeAttempts) {
        if (key == null) return;
        map.compute(key, (k, existing) -> {
            if (existing == null || existing.lastFailureAt().plusSeconds(STALE_RESET_SECONDS).isBefore(now)) {
                int failures = 1;
                long delay = computeDelaySeconds(failures, freeAttempts);
                return new AttemptState(failures, now, delay > 0 ? now.plusSeconds(delay) : null);
            }
            int failures = existing.failures() + 1;
            long delay = computeDelaySeconds(failures, freeAttempts);
            return new AttemptState(failures, now, delay > 0 ? now.plusSeconds(delay) : null);
        });
    }

    static long computeDelaySeconds(int failures, int freeAttempts) {
        if (failures <= freeAttempts) return 0L;
        int exponent = Math.min(10, failures - freeAttempts - 1);
        return Math.min(MAX_COOLDOWN_SECONDS, 1L << exponent);
    }

    private static String normalizeKey(String email) {
        return (email == null || email.isBlank()) ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    private static String normalizeIp(String ip) {
        return (ip == null || ip.isBlank()) ? null : ip.trim();
    }
}
