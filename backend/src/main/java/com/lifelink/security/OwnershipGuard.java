package com.lifelink.security;

import com.lifelink.entity.BloodRequest;
import com.lifelink.entity.DonorResponse;
import com.lifelink.entity.Hospital;
import com.lifelink.entity.NotificationLog;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.Objects;

/**
 * Central resource-ownership verifier so no controller or service exposes a
 * {@code findById} record without checking that the authenticated principal owns it.
 */
@Component
public class OwnershipGuard {

    public void requireRequestOwner(BloodRequest request, Long userId) {
        if (request == null || request.getRequester() == null
                || !Objects.equals(request.getRequester().getId(), userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your request");
        }
    }

    public void requireResponseOwner(DonorResponse response, Long donorUserId) {
        if (response == null || response.getDonor() == null
                || !Objects.equals(response.getDonor().getId(), donorUserId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your response");
        }
    }

    public void requireNotificationOwner(NotificationLog notification, Long userId) {
        if (notification == null || !Objects.equals(notification.getUserId(), userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your notification");
        }
    }

    public void requireHospitalOwner(Hospital hospital, Long userId) {
        if (hospital == null || hospital.getUser() == null
                || !Objects.equals(hospital.getUser().getId(), userId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Not your hospital");
        }
    }
}
