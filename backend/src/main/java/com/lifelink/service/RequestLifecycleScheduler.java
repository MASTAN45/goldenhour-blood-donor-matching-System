package com.lifelink.service;

import com.lifelink.entity.*;
import com.lifelink.realtime.RequestClosedEvent;
import com.lifelink.realtime.RequestProgressEvent;
import com.lifelink.repository.BloodRequestRepository;
import com.lifelink.repository.DonorProfileRepository;
import com.lifelink.repository.DonorResponseRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Handles expiration and reach deadline timeouts:
 * 1. Overdue requests (expires_at <= now) moved to EXPIRED, active and notified donors released.
 * 2. Accepted responses past reach deadline + 30 min transitioned to TIMEOUT, releasing the slot.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class RequestLifecycleScheduler {

    private final BloodRequestRepository requests;
    private final DonorResponseRepository responses;
    private final DonorProfileRepository donorProfiles;
    private final DonationLifecycleService lifecycle;
    private final ApplicationEventPublisher events;
    private final MatchingService matching;

    @Scheduled(fixedDelayString = "${lifelink.matching.tick-ms:15000}")
    @Transactional
    public void processOverdueAndDeadlines() {
        LocalDateTime now = LocalDateTime.now();

        // 1. Process expired requests
        List<BloodRequest> expired = requests.findByStatusInAndExpiresAtBefore(
                List.of(RequestStatus.OPEN, RequestStatus.PARTIALLY_FILLED), now);

        for (BloodRequest req : expired) {
            req.setStatus(RequestStatus.EXPIRED);
            requests.save(req);

            List<Long> notified = responses.findDonorIdsByStatus(req.getId(), DonorResponseStatus.NOTIFIED);
            List<Long> accepted = responses.findDonorIdsByStatus(req.getId(), DonorResponseStatus.ACCEPTED);
            responses.closeAllForRequest(req.getId(), now);

            List<Long> allToNotify = new ArrayList<>(notified);
            allToNotify.addAll(accepted);
            events.publishEvent(new RequestClosedEvent(req.getId(), "REQUEST_EXPIRED", allToNotify));
            log.info("Request {} expired, closed {} notified and {} accepted donors", req.getId(), notified.size(), accepted.size());
        }

        // 2. Process reach deadline timeouts on ACCEPTED responses
        List<DonorResponse> acceptedResponses = responses.findByStatus(DonorResponseStatus.ACCEPTED);
        for (DonorResponse dr : acceptedResponses) {
            BloodRequest req = dr.getRequest();
            LocalDateTime respondedAt = dr.getRespondedAt() != null ? dr.getRespondedAt() : dr.getCreatedAt();
            int reachMinutes = req.getReachWithinMinutes() != null ? req.getReachWithinMinutes() : 180;
            LocalDateTime reachDeadline = respondedAt.plusMinutes(reachMinutes);

            if (req.getExpiresAt() != null && req.getExpiresAt().isBefore(reachDeadline)) {
                reachDeadline = req.getExpiresAt();
            }

            // Deadline plus 30 minutes grace period
            LocalDateTime timeoutThreshold = reachDeadline.plusMinutes(30);

            if (now.isAfter(timeoutThreshold)) {
                // Transition to TIMEOUT
                responses.markTimeout(req.getId(), dr.getDonor().getId(), now);
                requests.releaseSlot(req.getId(), now);

                // Apply reliability penalty
                donorProfiles.findByUser_Id(dr.getDonor().getId()).ifPresent(p -> {
                    int change = lifecycle.calculateReliabilityChange(DonorResponseStatus.ACCEPTED, DonorResponseStatus.TIMEOUT);
                    p.setReliabilityScore(lifecycle.applyReliabilityChange(p.getReliabilityScore(), change));
                    donorProfiles.save(p);
                });

                events.publishEvent(new RequestProgressEvent(
                        req.getId(), req.getRequester().getId(), "DONOR_TIMEOUT",
                        req.getUnitsAccepted(), req.getUnitsNeeded(), req.getStatus().name(), null, null
                ));

                log.info("Donor {} timed out for request {} after reaching deadline {}", dr.getDonor().getId(), req.getId(), reachDeadline);

                // Re-trigger matching wave for released slot
                BloodRequest fresh = requests.findById(req.getId()).orElse(null);
                if (fresh != null && (fresh.getStatus() == RequestStatus.OPEN || fresh.getStatus() == RequestStatus.PARTIALLY_FILLED)) {
                    matching.notifyWave(fresh, fresh.getCurrentRadiusKm());
                }
            }
        }
    }
}
