package com.lifelink.service;

import com.lifelink.entity.*;
import com.lifelink.repository.*;
import com.lifelink.util.EmailDomainUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

/**
 * Handles request alert emails with sophisticated audience filtering:
 * - Compatible blood groups only
 * - Email verified and alerts enabled
 * - Not unsubscribed
 * - Not in cooldown period
 * - Not currently busy with another request
 * - Per-donor caps: 1 per request, 3 per 24h, 10 per 7d
 * - Exact blood group first, then expansion after delay
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class RequestAlertEmailService {
    
    private final EmailOutboxRepository outbox;
    private final UserRepository users;
    private final DonorProfileRepository donorProfiles;
    private final DonorResponseRepository responses;
    private final DonationLifecycleService lifecycle;
    private final CompatibilityService compatibility;
    
    private static final ZoneId INDIA_TZ = ZoneId.of("Asia/Kolkata");
    
    /**
     * Create email alerts for donors notified about a request.
     * Called from MatchingService after creating DonorResponse records.
     * 
     * @param request The blood request
     * @param exactGroupOnly If true, only alert exact blood group matches (for initial wave)
     */
    @Transactional
    public int createAlertsForRequest(BloodRequest request, boolean exactGroupOnly) {
        List<DonorResponse> donorResponses = responses.findByRequest_IdOrderByIdAsc(request.getId());
        int alertsCreated = 0;
        
        for (DonorResponse donorResponse : donorResponses) {
            if (donorResponse.getStatus() != DonorResponseStatus.NOTIFIED) {
                continue; // Only alert for NOTIFIED status
            }
            
            User donor = donorResponse.getDonor();
            DonorProfile profile = donorProfiles.findByUser_Id(donor.getId()).orElse(null);
            
            if (profile == null) {
                continue;
            }
            
            // Check if this is exact match or compatible
            boolean isExactMatch = profile.getBloodGroup() == request.getBloodGroupNeeded();
            
            if (exactGroupOnly && !isExactMatch) {
                continue; // Skip non-exact matches in exact-only mode
            }
            
            EmailType emailType = switch (request.getUrgency()) {
                case CRITICAL -> EmailType.REQUEST_ALERT_CRITICAL;
                case URGENT -> EmailType.REQUEST_ALERT_URGENT;
                case ROUTINE -> EmailType.REQUEST_ALERT_ROUTINE;
            };

            // Apply audience filters with explicit outbox audit trail
            String ineligibility = checkIneligibilityReason(donor, profile, request);
            if (ineligibility != null) {
                log.debug("Donor {} not eligible for email alert: request {}, reason: {}", donor.getId(), request.getId(), ineligibility);
                recordSkippedOutbox(donor, request, emailType, "NOT_ELIGIBLE: " + ineligibility);
                continue;
            }

            // Check per-donor caps
            String capReason = checkCapsReason(donor.getId(), request.getId());
            if (capReason != null) {
                log.debug("Donor {} exceeds email caps, skipping alert for request {}, reason: {}", donor.getId(), request.getId(), capReason);
                recordSkippedOutbox(donor, request, emailType, "RATE_LIMITED: " + capReason);
                continue;
            }

            // Reserved test domains (.test, etc.) marked SKIPPED so demo seeded donors don't consume budget
            if (EmailDomainUtils.isTestDomain(donor.getEmail())) {
                recordSkippedOutbox(donor, request, emailType, "TEST_DOMAIN");
                log.debug("Skipped email alert to test domain {} for request {}", donor.getEmail(), request.getId());
                continue;
            }

            try {
                EmailOutbox email = EmailOutbox.builder()
                        .user(donor)
                        .emailType(emailType)
                        .request(request)
                        .status(EmailStatus.PENDING)
                        .build();
                outbox.save(email);
                alertsCreated++;
            } catch (Exception e) {
                // Duplicate key - already queued or sent email for this user+request combination
                log.debug("Email already queued for donor {} and request {}", donor.getId(), request.getId());
            }
        }
        
        log.info("Created {} email alerts for request {} (exactOnly={})", 
            alertsCreated, request.getId(), exactGroupOnly);
        return alertsCreated;
    }
    
    /**
     * Check if donor is eligible to receive email alerts.
     * Returns null if eligible, or a plain-text reason code if ineligible.
     */
    private String checkIneligibilityReason(User donor, DonorProfile profile, BloodRequest request) {
        // Must have email alerts enabled
        if (!donor.isEmailAlertsEnabled()) {
            return "ALERTS_DISABLED";
        }
        
        // Must not be unsubscribed
        if (donor.getEmailUnsubscribedAt() != null) {
            return "UNSUBSCRIBED";
        }
        
        // Must not be in cooldown
        if (isInCooldown(profile)) {
            return "COOLDOWN";
        }
        
        // Must not have active commitment
        if (hasActiveCommitment(donor.getId())) {
            return "ACTIVE_COMMITMENT";
        }
        
        // Must pass general eligibility checks
        LocalDate today = LocalDate.now(INDIA_TZ);
        List<String> exclusions = compatibility.exclusionReasons(profile, today);
        if (!exclusions.isEmpty()) {
            return "EXCLUSIONS: " + String.join(", ", exclusions);
        }
        
        return null;
    }

    private void recordSkippedOutbox(User donor, BloodRequest request, EmailType emailType, String reason) {
        try {
            Optional<EmailOutbox> existing = outbox.findByUser_IdAndEmailTypeAndRequest_Id(donor.getId(), emailType, request.getId());
            if (existing.isEmpty()) {
                EmailOutbox email = EmailOutbox.builder()
                        .user(donor)
                        .emailType(emailType)
                        .request(request)
                        .status(EmailStatus.SKIPPED)
                        .lastError(reason)
                        .build();
                outbox.save(email);
            }
        } catch (Exception e) {
            log.debug("Could not record skipped outbox row: {}", e.getMessage());
        }
    }
    
    private boolean isInCooldown(DonorProfile profile) {
        LocalDate nextEligible = lifecycle.calculateNextEligibleDate(profile);
        if (nextEligible == null) {
            return false;
        }
        LocalDate today = LocalDate.now(INDIA_TZ);
        return nextEligible.isAfter(today);
    }
    
    private boolean hasActiveCommitment(Long donorUserId) {
        return responses.findActiveCommitmentForDonor(donorUserId)
                .map(r -> r.getStatus() == DonorResponseStatus.ACCEPTED)
                .orElse(false);
    }
    
    /**
     * Check per-donor email caps:
     * - 1 per request (enforced by UNIQUE constraint in DB)
     * - 3 request alerts per 24 hours
     * - 10 request alerts per 7 days
     */
    private String checkCapsReason(Long donorUserId, Long requestId) {
        List<EmailType> requestAlertTypes = List.of(
            EmailType.REQUEST_ALERT_CRITICAL,
            EmailType.REQUEST_ALERT_URGENT,
            EmailType.REQUEST_ALERT_ROUTINE
        );
        LocalDateTime twentyFourHoursAgo = LocalDateTime.now().minusHours(24);
        long sentLast24h = outbox.countRequestAlertsSince(
            donorUserId, requestAlertTypes, twentyFourHoursAgo);
        if (sentLast24h >= 3) {
            return "DAILY_CAP_3_REACHED";
        }
        LocalDateTime sevenDaysAgo = LocalDateTime.now().minusDays(7);
        long sentLast7d = outbox.countRequestAlertsSince(
            donorUserId, requestAlertTypes, sevenDaysAgo);
        if (sentLast7d >= 10) {
            return "WEEKLY_CAP_10_REACHED";
        }
        return null;
    }

    private boolean checkEmailCaps(Long donorUserId, Long requestId) {
        return checkCapsReason(donorUserId, requestId) == null;
    }
    
    /**
     * Schedule expansion emails for compatible (non-exact) groups after delay.
     * Called by scheduler after delay period based on urgency:
     * - CRITICAL: 5 minutes
     * - URGENT: 15 minutes  
     * - ROUTINE: 60 minutes
     */
    @Transactional
    public int createExpansionAlerts(Long requestId) {
        BloodRequest request = outbox.findById(requestId)
                .map(EmailOutbox::getRequest)
                .orElse(null);
        
        if (request == null) {
            // Try to find request directly from repository
            List<DonorResponse> donorResponses = responses.findByRequest_IdOrderByIdAsc(requestId);
            if (donorResponses.isEmpty()) {
                return 0;
            }
            request = donorResponses.get(0).getRequest();
        }
        
        // Only expand if request is still not filled
        if (request.getStatus() == RequestStatus.FILLED || 
            request.getStatus() == RequestStatus.CANCELLED) {
            return 0;
        }
        
        // Send to compatible groups (not exact matches, those were already sent)
        return createAlertsForRequest(request, false);
    }
}
