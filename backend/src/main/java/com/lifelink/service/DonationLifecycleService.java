package com.lifelink.service;

import com.lifelink.entity.*;
import com.lifelink.exception.DonorBusyException;
import com.lifelink.exception.DonorInCooldownException;
import com.lifelink.exception.InvalidStateTransitionException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class DonationLifecycleService {
    private static final ZoneId INDIA_TZ = ZoneId.of("Asia/Kolkata");
    
    private static final Map<DonorResponseStatus, Set<DonorResponseStatus>> ALLOWED_TRANSITIONS = Map.of(
        DonorResponseStatus.NOTIFIED, EnumSet.of(
            DonorResponseStatus.ACCEPTED, 
            DonorResponseStatus.DECLINED, 
            DonorResponseStatus.AUTO_CLOSED
        ),
        DonorResponseStatus.ACCEPTED, EnumSet.of(
            DonorResponseStatus.CONFIRMED_DONATED,
            DonorResponseStatus.WITHDRAWN,
            DonorResponseStatus.NO_SHOW,
            DonorResponseStatus.TIMEOUT
        ),
        DonorResponseStatus.DECLINED, EnumSet.noneOf(DonorResponseStatus.class),
        DonorResponseStatus.AUTO_CLOSED, EnumSet.noneOf(DonorResponseStatus.class),
        DonorResponseStatus.CONFIRMED_DONATED, EnumSet.noneOf(DonorResponseStatus.class),
        DonorResponseStatus.WITHDRAWN, EnumSet.noneOf(DonorResponseStatus.class),
        DonorResponseStatus.NO_SHOW, EnumSet.noneOf(DonorResponseStatus.class),
        DonorResponseStatus.TIMEOUT, EnumSet.noneOf(DonorResponseStatus.class)
    );

    public void validateTransition(DonorResponseStatus from, DonorResponseStatus to) {
        Set<DonorResponseStatus> allowed = ALLOWED_TRANSITIONS.get(from);
        if (allowed == null || !allowed.contains(to)) {
            throw new InvalidStateTransitionException(
                String.format("Cannot transition from %s to %s", from, to)
            );
        }
    }

    public void checkDonorEligibility(DonorProfile donor) {
        LocalDate nextEligible = calculateNextEligibleDate(donor);
        LocalDate today = LocalDate.now(INDIA_TZ);
        
        if (nextEligible != null && nextEligible.isAfter(today)) {
            throw new DonorInCooldownException(nextEligible);
        }
    }

    public LocalDate calculateNextEligibleDate(DonorProfile donor) {
        if (donor.getLastDonationDate() == null) {
            return null;
        }
        
        int cooldownDays = switch (donor.getGender()) {
            case MALE -> 90;
            case FEMALE, OTHER, PREFER_NOT_TO_SAY -> 120;
            default -> 120;
        };
        
        return donor.getLastDonationDate().plusDays(cooldownDays);
    }

    public int calculateReliabilityChange(DonorResponseStatus from, DonorResponseStatus to) {
        if (from == DonorResponseStatus.ACCEPTED) {
            return switch (to) {
                case CONFIRMED_DONATED -> 2;
                case WITHDRAWN -> -3;
                case NO_SHOW -> -10;
                case TIMEOUT -> -5;
                default -> 0;
            };
        }
        return 0;
    }

    public int applyReliabilityChange(int current, int change) {
        int newScore = current + change;
        return Math.max(0, Math.min(100, newScore));
    }

    public void checkActiveCommitment(DonorResponse existingCommitment) {
        if (existingCommitment != null && 
            existingCommitment.getStatus() == DonorResponseStatus.ACCEPTED) {
            BloodRequest req = existingCommitment.getRequest();
            throw new DonorBusyException(
                req.getId(),
                req.getHospital().getName(),
                existingCommitment.getRespondedAt()
            );
        }
    }

    public Integer getDefaultReachWindow(Urgency urgency) {
        return switch (urgency) {
            case CRITICAL -> 60;
            case URGENT -> 180;
            case ROUTINE -> null;
        };
    }
}
