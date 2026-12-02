package com.lifelink.service;

import com.lifelink.entity.*;
import com.lifelink.exception.DonorBusyException;
import com.lifelink.exception.RequestAlreadyFilledException;
import com.lifelink.realtime.RequestProgressEvent;
import com.lifelink.repository.BloodRequestRepository;
import com.lifelink.repository.DonationRecordRepository;
import com.lifelink.repository.DonorProfileRepository;
import com.lifelink.repository.DonorResponseRepository;
import com.lifelink.repository.EmailOutboxRepository;
import com.lifelink.security.OwnershipGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Race-condition-safe accept flow.
 * 1) claimSlot: atomic conditional UPDATE on the request row (the database is the final arbiter).
 * 2) markAccepted: moves this donor NOTIFIED -> ACCEPTED (UNIQUE(request_id, donor_id) keeps it idempotent).
 * 3) Any failure rolls the whole transaction back, so a slot is never leaked.
 * Realtime events are published here and delivered only after the commit.
 * On withdraw/no-show: slot is released, then a new matching wave is triggered to fill the freed slot.
 */
@Service
@RequiredArgsConstructor
public class AcceptService {
    private final BloodRequestRepository requests;
    private final DonorResponseRepository responses;
    private final DonorProfileRepository donorProfiles;
    private final DonationRecordRepository donationRecords;
    private final DonationLifecycleService lifecycle;
    private final ApplicationEventPublisher events;
    private final EmailOutboxRepository outbox;
    private final MatchingService matching;
    private OwnershipGuard ownershipGuard = new OwnershipGuard();

    @Autowired(required = false)
    public void setOwnershipGuard(OwnershipGuard ownershipGuard) {
        if (ownershipGuard != null) this.ownershipGuard = ownershipGuard;
    }

    public record AcceptResult(String status, int position, int of) {
    }

    @Transactional
    public AcceptResult accept(Long requestId, Long donorUserId) {
        LocalDateTime now = LocalDateTime.now();

        // Check cooldown eligibility
        DonorProfile profile = donorProfiles.findByUser_Id(donorUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "No donor profile"));
        lifecycle.checkDonorEligibility(profile);

        // Check for active commitment
        DonorResponse activeCommitment = responses.findActiveCommitmentForDonor(donorUserId).orElse(null);
        lifecycle.checkActiveCommitment(activeCommitment);

        DonorResponse existing = responses.findByRequest_IdAndDonor_Id(requestId, donorUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "You were not notified for this request"));

        if (existing.getStatus() == DonorResponseStatus.ACCEPTED) {
            BloodRequest r = requests.findById(requestId).orElseThrow();
            return new AcceptResult("ACCEPTED", r.getUnitsAccepted(), r.getUnitsNeeded());
        }
        if (existing.getStatus() != DonorResponseStatus.NOTIFIED) {
            throw new RequestAlreadyFilledException();
        }
        
        // Claim slot
        if (requests.claimSlot(requestId, now) == 0) {
            throw new RequestAlreadyFilledException();
        }
        
        try {
            // Mark accepted - will fail if unique active_flag constraint violated
            if (responses.markAccepted(requestId, donorUserId, now) == 0) {
                throw new RequestAlreadyFilledException();
            }
        } catch (DataIntegrityViolationException e) {
            // Constraint violation means donor became busy between our check and DB insert
            // Transaction will rollback the slot claim automatically
            String msg = e.getMessage();
            if (msg != null && msg.contains("unique_active_commitment")) {
                // Throw DONOR_BUSY directly - the active commitment exists in another transaction
                throw new DonorBusyException(requestId, "Another request", now);
            }
            throw e;
        }

        BloodRequest r = requests.findById(requestId).orElseThrow();
        events.publishEvent(new RequestProgressEvent(requestId, r.getRequester().getId(), "DONOR_ACCEPTED",
                r.getUnitsAccepted(), r.getUnitsNeeded(), r.getStatus().name(), null, null));
        if (r.getStatus() == RequestStatus.FILLED) {
            List<Long> closed = responses.findDonorIdsByStatus(requestId, DonorResponseStatus.NOTIFIED);
            responses.closeOthers(requestId, now);
            events.publishEvent(new RequestFilledEvent(requestId, r.getRequester().getId(), closed));
        }
        return new AcceptResult("ACCEPTED", r.getUnitsAccepted(), r.getUnitsNeeded());
    }

    @Transactional
    public void decline(Long requestId, Long donorUserId) {
        int changed = responses.markDeclined(requestId, donorUserId, LocalDateTime.now());
        if (changed > 0) {
            requests.findById(requestId).ifPresent(r -> events.publishEvent(new RequestProgressEvent(
                    requestId, r.getRequester().getId(), "DONOR_DECLINED",
                    r.getUnitsAccepted(), r.getUnitsNeeded(), r.getStatus().name(), null, null)));
        }
    }

    @Transactional
    public void withdraw(Long requestId, Long donorUserId) {
        LocalDateTime now = LocalDateTime.now();
        
        DonorResponse response = responses.findByRequest_IdAndDonor_Id(requestId, donorUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Response not found"));
        
        lifecycle.validateTransition(response.getStatus(), DonorResponseStatus.WITHDRAWN);
        
        if (responses.markWithdrawn(requestId, donorUserId, now) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Response is no longer in ACCEPTED state");
        }
        
        // Release slot atomically
        requests.releaseSlot(requestId, now);
        
        // Apply reliability penalty
        DonorProfile profile = donorProfiles.findByUser_Id(donorUserId).orElseThrow();
        int change = lifecycle.calculateReliabilityChange(DonorResponseStatus.ACCEPTED, DonorResponseStatus.WITHDRAWN);
        profile.setReliabilityScore(lifecycle.applyReliabilityChange(profile.getReliabilityScore(), change));
        donorProfiles.save(profile);
        
        BloodRequest r = requests.findById(requestId).orElseThrow();
        events.publishEvent(new RequestProgressEvent(
                requestId, r.getRequester().getId(), "DONOR_WITHDRAWN",
                r.getUnitsAccepted(), r.getUnitsNeeded(), r.getStatus().name(), null, null));
        
        // Trigger re-matching: a slot is now free; alert donors who weren't in the original wave.
        BloodRequest fresh = requests.findById(requestId).orElseThrow();
        if (fresh.getStatus() == RequestStatus.OPEN || fresh.getStatus() == RequestStatus.PARTIALLY_FILLED) {
            matching.notifyWave(fresh, fresh.getCurrentRadiusKm());
        }
    }

    @Transactional
    public void noShow(Long responseId, Long hospitalUserId) {
        LocalDateTime now = LocalDateTime.now();
        
        DonorResponse response = responses.findById(responseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Response not found"));
        
        BloodRequest request = response.getRequest();
        ownershipGuard.requireRequestOwner(request, hospitalUserId);
        
        lifecycle.validateTransition(response.getStatus(), DonorResponseStatus.NO_SHOW);
        
        if (responses.markNoShow(responseId, now) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Response is no longer in ACCEPTED state");
        }
        
        // Release slot atomically
        requests.releaseSlot(request.getId(), now);
        
        // Apply heavy reliability penalty
        DonorProfile profile = donorProfiles.findByUser_Id(response.getDonor().getId()).orElseThrow();
        int change = lifecycle.calculateReliabilityChange(DonorResponseStatus.ACCEPTED, DonorResponseStatus.NO_SHOW);
        profile.setReliabilityScore(lifecycle.applyReliabilityChange(profile.getReliabilityScore(), change));
        profile.setNoShowCount(profile.getNoShowCount() + 1);
        donorProfiles.save(profile);
        
        events.publishEvent(new RequestProgressEvent(
                request.getId(), request.getRequester().getId(), "DONOR_NO_SHOW",
                request.getUnitsAccepted(), request.getUnitsNeeded(), request.getStatus().name(), null, null));
        
        // Queue a notification to the no-show donor explaining why they were marked absent.
        try {
            outbox.save(EmailOutbox.builder()
                    .user(response.getDonor())
                    .emailType(EmailType.COOLDOWN_REMINDER)
                    .request(request)
                    .build());
        } catch (Exception ignored) { /* do not fail the no-show action */ }

        // Trigger re-matching: a slot is now free; alert donors who weren't in the original wave.
        BloodRequest fresh = requests.findById(request.getId()).orElseThrow();
        if (fresh.getStatus() == RequestStatus.OPEN || fresh.getStatus() == RequestStatus.PARTIALLY_FILLED) {
            matching.notifyWave(fresh, fresh.getCurrentRadiusKm());
        }
    }

    @Transactional
    public void confirmDonation(Long responseId, Long hospitalUserId) {
        LocalDateTime now = LocalDateTime.now();
        
        DonorResponse response = responses.findById(responseId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Response not found"));
        
        BloodRequest request = response.getRequest();
        ownershipGuard.requireRequestOwner(request, hospitalUserId);
        
        lifecycle.validateTransition(response.getStatus(), DonorResponseStatus.CONFIRMED_DONATED);
        
        if (responses.markConfirmedDonated(responseId, now) == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Response is no longer in ACCEPTED state");
        }
        
        DonorProfile profile = donorProfiles.findByUser_Id(response.getDonor().getId()).orElseThrow();
        
        // Insert donation record
        donationRecords.save(DonationRecord.builder()
                .request(request)
                .donor(response.getDonor())
                .units(1)
                .donatedAt(now)
                .verifiedBy(hospitalUserId)
                .build());
        
        // Update donor profile
        profile.setLastDonationDate(now.toLocalDate());
        profile.setTotalDonations(profile.getTotalDonations() + 1);
        profile.setTotalUnitsDonated(profile.getTotalUnitsDonated() + 1);
        
        // Apply reliability boost
        int change = lifecycle.calculateReliabilityChange(DonorResponseStatus.ACCEPTED, DonorResponseStatus.CONFIRMED_DONATED);
        profile.setReliabilityScore(lifecycle.applyReliabilityChange(profile.getReliabilityScore(), change));
        donorProfiles.save(profile);
        
        // Check if request becomes FULFILLED
        long confirmedCount = requests.countConfirmedDonations(request.getId());
        if (request.getStatus() == RequestStatus.FILLED && confirmedCount >= request.getUnitsNeeded()) {
            request.setStatus(RequestStatus.FULFILLED);
            requests.save(request);
        }
        
        events.publishEvent(new RequestProgressEvent(
                request.getId(), request.getRequester().getId(), "DONATION_CONFIRMED",
                request.getUnitsAccepted(), request.getUnitsNeeded(), request.getStatus().name(), null, null));
        
        // Queue donation thank-you email
        try {
            outbox.save(EmailOutbox.builder()
                    .user(response.getDonor())
                    .emailType(EmailType.DONATION_THANK_YOU)
                    .request(request)
                    .build());
        } catch (Exception e) {
            // Log but don't fail the confirmation
        }
    }
}