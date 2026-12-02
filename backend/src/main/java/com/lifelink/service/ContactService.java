package com.lifelink.service;

import com.lifelink.dto.ContactDtos.HospitalContactView;
import com.lifelink.entity.BloodRequest;
import com.lifelink.entity.DonorResponse;
import com.lifelink.entity.DonorResponseStatus;
import com.lifelink.entity.Hospital;
import com.lifelink.entity.Urgency;
import com.lifelink.repository.DonorResponseRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class ContactService {
    private final DonorResponseRepository responses;

    @Transactional(readOnly = true)
    public HospitalContactView forAcceptedDonor(Long requestId, Long donorUserId) {
        DonorResponse dr = responses.findByRequest_IdAndDonor_Id(requestId, donorUserId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Not available"));
        if (dr.getStatus() != DonorResponseStatus.ACCEPTED && dr.getStatus() != DonorResponseStatus.CONFIRMED_DONATED) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Hospital contact details are shown after you accept");
        }
        BloodRequest r = dr.getRequest();
        Hospital h = r.getHospital();

        // Compute reach deadline server-side so the frontend does not need localStorage.
        // Window: CRITICAL 60 min, URGENT 180 min, ROUTINE → no window (null).
        LocalDateTime reachDeadline = computeReachDeadline(dr.getRespondedAt(), r.getUrgency(), r.getExpiresAt());

        return new HospitalContactView(r.getId(), h.getName(), h.getAddress(), h.getCity(), h.getPhone(),
                r.getLatitude(), r.getLongitude(), r.getBloodGroupNeeded(), r.getUnitsNeeded(), r.getUrgency(),
                r.getStatus(), r.getExpiresAt(), reachDeadline);
    }

    /** Returns the earlier of (acceptedAt + window) and expiresAt, or null for ROUTINE. */
    static LocalDateTime computeReachDeadline(LocalDateTime acceptedAt, Urgency urgency, LocalDateTime expiresAt) {
        if (acceptedAt == null) return null;
        Integer windowMinutes = switch (urgency) {
            case CRITICAL -> 60;
            case URGENT -> 180;
            case ROUTINE -> null;
        };
        if (windowMinutes == null) return null;
        LocalDateTime windowDeadline = acceptedAt.plusMinutes(windowMinutes);
        return windowDeadline.isBefore(expiresAt) ? windowDeadline : expiresAt;
    }
}