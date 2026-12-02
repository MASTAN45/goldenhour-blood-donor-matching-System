package com.lifelink.security;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Enforces recent password re-entry (step-up confirmation within 10 minutes)
 * before sensitive admin actions (donor PII reveal, suspensions, exports).
 */
@Service
public class AdminStepUpService {
    public static final Duration STEP_UP_TTL = Duration.ofMinutes(10);

    private final Map<Long, Instant> verifiedAdmins = new ConcurrentHashMap<>();
    private final Clock clock;

    @Autowired
    public AdminStepUpService(Clock clock) {
        this.clock = clock != null ? clock : Clock.system(ZoneId.of("Asia/Kolkata"));
    }

    public AdminStepUpService() {
        this(Clock.system(ZoneId.of("Asia/Kolkata")));
    }

    public void recordStepUp(Long adminUserId) {
        if (adminUserId != null) {
            verifiedAdmins.put(adminUserId, clock.instant());
        }
    }

    public void revokeStepUp(Long adminUserId) {
        if (adminUserId != null) {
            verifiedAdmins.remove(adminUserId);
        }
    }

    public boolean isVerified(Long adminUserId) {
        if (adminUserId == null) return false;
        Instant verifiedAt = verifiedAdmins.get(adminUserId);
        if (verifiedAt == null) return false;
        Instant expiresAt = verifiedAt.plus(STEP_UP_TTL);
        if (!clock.instant().isBefore(expiresAt)) {
            verifiedAdmins.remove(adminUserId);
            return false;
        }
        return true;
    }

    public long remainingSeconds(Long adminUserId) {
        if (adminUserId == null) return 0L;
        Instant verifiedAt = verifiedAdmins.get(adminUserId);
        if (verifiedAt == null) return 0L;
        long rem = Duration.between(clock.instant(), verifiedAt.plus(STEP_UP_TTL)).getSeconds();
        if (rem <= 0) {
            verifiedAdmins.remove(adminUserId);
            return 0L;
        }
        return rem;
    }

    public void requireRecentStepUp(Long adminUserId) {
        if (!isVerified(adminUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "STEP_UP_REQUIRED: Please re-enter your admin password to confirm this sensitive action.");
        }
    }
}
