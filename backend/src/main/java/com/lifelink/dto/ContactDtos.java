package com.lifelink.dto;

import com.lifelink.entity.BloodGroup;
import com.lifelink.entity.RequestStatus;
import com.lifelink.entity.Urgency;
import java.time.LocalDateTime;

public final class ContactDtos {
    private ContactDtos() {
    }

    /**
     * Shown only to donors who accepted: where to go, who to call, and how urgent it is.
     * reachDeadline is the server-computed time by which the donor must reach the hospital
     * (acceptedAt + urgency reach window, capped at expiresAt). Null for ROUTINE urgency.
     */
    public record HospitalContactView(Long requestId, String hospitalName, String address, String city, String phone,
                                      Double latitude, Double longitude, BloodGroup bloodGroup, int unitsNeeded,
                                      Urgency urgency, RequestStatus status, LocalDateTime expiresAt,
                                      LocalDateTime reachDeadline) {
    }
}