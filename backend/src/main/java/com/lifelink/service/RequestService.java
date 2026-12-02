package com.lifelink.service;

import com.lifelink.dto.RequestDtos;
import com.lifelink.dto.RequestDtos.*;
import com.lifelink.entity.*;
import com.lifelink.repository.*;
import com.lifelink.realtime.RequestClosedEvent;
import com.lifelink.security.OwnershipGuard;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class RequestService {
    private final BloodRequestRepository requests;
    private final HospitalRepository hospitals;
    private final UserRepository users;
    private final DonorResponseRepository responses;
    private final DonorProfileRepository donorProfiles;
    private final MatchingService matching;
    private final CompatibilityService compatibility;
    private final DonationRecordRepository donationRecords;
    private final GeoService geo;
    private final ApplicationEventPublisher events;
    private OwnershipGuard ownershipGuard = new OwnershipGuard();

    @Autowired(required = false)
    public void setOwnershipGuard(OwnershipGuard ownershipGuard) {
        if (ownershipGuard != null) this.ownershipGuard = ownershipGuard;
    }

    @Value("${lifelink.expiry.critical-hours:6}")
    private int criticalHours;
    @Value("${lifelink.expiry.urgent-hours:24}")
    private int urgentHours;
    @Value("${lifelink.expiry.routine-hours:168}")
    private int routineHours;
    @Value("${lifelink.matching.waves:5,10,25}")
    private String wavesCsv;

    /** Creates the request and immediately runs wave 1 (the first, smallest radius). */
    @Transactional
    public MineView create(Long userId, CreateRequest in) {
        Hospital h = hospitals.findFirstByUser_Id(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN, "No hospital profile for this account"));
        if (!h.isVerified()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Hospital is not verified yet");
        }
        double lat = in.latitude() != null ? in.latitude() : h.getLatitude();
        double lon = in.longitude() != null ? in.longitude() : h.getLongitude();
        if (!geo.isValidIndiaCoordinate(lat, lon)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Coordinates must be within India (lat 5-40, lon 65-100)");
        }
        LocalDateTime now = LocalDateTime.now();
        long hours = switch (in.urgency()) {
            case CRITICAL -> criticalHours;
            case URGENT -> urgentHours;
            default -> routineHours;
        };
        int firstRadius = Integer.parseInt(wavesCsv.split(",")[0].trim());
        String name = com.lifelink.util.TextSanitizer.cleanAndLimit(in.patientName(), 100);
        if (name == null || name.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Patient name is invalid");
        }
        
        Integer reachWindow = in.reachWithinMinutes();
        if (reachWindow == null) {
            reachWindow = matching.getDefaultReachWindow(in.urgency());
        }

        BloodRequest saved = requests.save(BloodRequest.builder()
                .hospital(h).requester(users.getReferenceById(userId))
                .patientNameMasked(name.substring(0, 1).toUpperCase() + "***")
                .bloodGroupNeeded(in.bloodGroup())
                .component(in.component() != null ? in.component() : BloodComponent.WHOLE_BLOOD)
                .unitsNeeded(in.units()).urgency(in.urgency())
                .latitude(lat).longitude(lon)
                .currentRadiusKm(firstRadius).lastWaveAt(now)
                .reachWithinMinutes(reachWindow)
                .notes(com.lifelink.util.TextSanitizer.cleanAndLimit(in.notes(), 500)).expiresAt(now.plusHours(hours))
                .build());

        matching.notifyWave(saved, firstRadius);
        return toMine(saved, responses.findByRequest_IdOrderByIdAsc(saved.getId()));
    }

    @Transactional(readOnly = true)
    public List<NearbyView> nearbyFor(Long donorUserId) {
        LocalDateTime now = LocalDateTime.now();
        DonorProfile profile = donorProfiles.findByUser_Id(donorUserId).orElse(null);
        if (profile == null) {
            return List.of();
        }

        return responses.findByDonor_IdAndStatusInOrderByIdDesc(donorUserId,
                        List.of(DonorResponseStatus.NOTIFIED, DonorResponseStatus.ACCEPTED, DonorResponseStatus.AUTO_CLOSED))
                .stream()
                .filter(dr -> dr.getStatus() != DonorResponseStatus.NOTIFIED || isOpen(dr.getRequest(), now))
                .limit(50)
                .map(dr -> {
                    BloodRequest r = dr.getRequest();
                    Hospital h = r.getHospital();
                    
                    String matchType = r.getBloodGroupNeeded() == profile.getBloodGroup() ? "EXACT" : "COMPATIBLE";
                    
                    boolean actionable = false;
                    String blockedReason = null;
                    
                    if (dr.getStatus() == DonorResponseStatus.NOTIFIED) {
                        if (r.getStatus() == RequestStatus.FILLED || r.getStatus() == RequestStatus.CANCELLED) {
                            blockedReason = "FILLED";
                        } else if (r.getExpiresAt().isBefore(now)) {
                            blockedReason = "EXPIRED";
                        } else {
                            DonorResponse activeCommitment = responses.findActiveCommitment(donorUserId).orElse(null);
                            if (activeCommitment != null && activeCommitment.getStatus() == DonorResponseStatus.ACCEPTED) {
                                blockedReason = "DONOR_BUSY";
                            } else {
                                java.time.LocalDate nextEligible = matching.calculateNextEligibleDate(profile);
                                java.time.LocalDate today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
                                if (nextEligible != null && nextEligible.isAfter(today)) {
                                    blockedReason = "DONOR_IN_COOLDOWN";
                                } else {
                                    actionable = true;
                                }
                            }
                        }
                    }
                    
                    return new NearbyView(r.getId(), h.getName(), h.getCity(), h.getLatitude(), h.getLongitude(),
                            r.getBloodGroupNeeded(), r.getUnitsNeeded(), r.getUnitsAccepted(), r.getUrgency(),
                            r.getStatus(), r.getExpiresAt(), dr.getDistanceKm(), dr.getStatus(),
                            matchType, actionable, blockedReason);
                }).toList();
    }

    @Transactional(readOnly = true)
    public List<RequestDtos.DonorResponseView> donorResponses(Long donorId) {
        return responses.findByDonor_IdOrderByIdDesc(donorId)
                .stream()
                .map(dr -> new RequestDtos.DonorResponseView(
                        dr.getId(),
                        dr.getRequest().getId(),
                        dr.getRequest().getHospital().getName(),
                        dr.getRequest().getBloodGroupNeeded(),
                        dr.getRequest().getUrgency(),
                        dr.getStatus(),
                        dr.getDistanceKm(),
                        dr.getRespondedAt(),
                        dr.getRequest().getStatus(),
                        dr.getRequest().getExpiresAt()
                ))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<MineView> mine(Long userId) {
        return requests.findByRequester_IdOrderByCreatedAtDesc(userId).stream()
                .map(r -> toMine(r, responses.findByRequest_IdOrderByIdAsc(r.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public TrackerView tracker(Long requestId, Long userId) {
        BloodRequest r = owned(requestId, userId);
        List<DonorResponse> rs = responses.findByRequest_IdOrderByIdAsc(requestId);
        int[] n = {0};
        List<ResponseView> views = rs.stream().map(dr -> {
            n[0]++;
            DonorProfile p = donorProfiles.findByUser_Id(dr.getDonor().getId()).orElse(null);
            boolean revealed = dr.getStatus() == DonorResponseStatus.ACCEPTED
                    || dr.getStatus() == DonorResponseStatus.CONFIRMED_DONATED;
            return new ResponseView(dr.getId(), "Donor " + n[0], p == null ? null : p.getBloodGroup(), dr.getStatus(),
                    dr.getDistanceKm(),
                    revealed && p != null ? p.getFullName() : null,
                    revealed ? dr.getDonor().getPhone() : null);
        }).toList();
        return new TrackerView(toMine(r, rs), views);
    }

    @Transactional
    public MineView cancel(Long requestId, Long userId) {
        BloodRequest r = owned(requestId, userId);
        if (r.getStatus() != RequestStatus.OPEN && r.getStatus() != RequestStatus.PARTIALLY_FILLED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Request is already closed");
        }
        r.setStatus(RequestStatus.CANCELLED);
        requests.saveAndFlush(r);
        List<Long> toNotify = responses.findDonorIdsByStatus(requestId, DonorResponseStatus.NOTIFIED);
        List<Long> accepted = responses.findDonorIdsByStatus(requestId, DonorResponseStatus.ACCEPTED);
        responses.closeAllForRequest(requestId, LocalDateTime.now());
        List<Long> allToNotify = new java.util.ArrayList<>(toNotify);
        allToNotify.addAll(accepted);
        events.publishEvent(new RequestClosedEvent(requestId, "REQUEST_CANCELLED", allToNotify));
        return toMine(r, responses.findByRequest_IdOrderByIdAsc(requestId));
    }

    private BloodRequest owned(Long requestId, Long userId) {
        BloodRequest r = requests.findById(requestId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Request not found"));
        ownershipGuard.requireRequestOwner(r, userId);
        return r;
    }

    private boolean isOpen(BloodRequest r, LocalDateTime now) {
        return (r.getStatus() == RequestStatus.OPEN || r.getStatus() == RequestStatus.PARTIALLY_FILLED)
                && r.getExpiresAt().isAfter(now);
    }

    private MineView toMine(BloodRequest r, List<DonorResponse> rs) {
        long accepted = rs.stream().filter(x -> x.getStatus() == DonorResponseStatus.ACCEPTED
                || x.getStatus() == DonorResponseStatus.CONFIRMED_DONATED).count();
        long declined = rs.stream().filter(x -> x.getStatus() == DonorResponseStatus.DECLINED).count();
        return new MineView(r.getId(), r.getBloodGroupNeeded(), r.getUnitsNeeded(), r.getUnitsAccepted(),
                r.getUrgency(), r.getStatus(), r.getExpiresAt(), r.getCurrentRadiusKm(), rs.size(), accepted, declined);
    }

    @Transactional(readOnly = true)
    public RequestDtos.DonorProfileView getDonorProfileView(Long userId) {
        DonorProfile p = donorProfiles.findByUser_Id(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Donor profile not found"));
        
        User user = users.getReferenceById(userId);
        
        RequestDtos.ActiveCommitmentView activeCommitment = null;
        DonorResponse commitment = responses.findActiveCommitment(userId).orElse(null);
        if (commitment != null && commitment.getStatus() == DonorResponseStatus.ACCEPTED) {
            BloodRequest req = commitment.getRequest();
            Hospital h = req.getHospital();
            LocalDateTime reachDeadline = commitment.getRespondedAt().plusMinutes(
                req.getReachWithinMinutes() != null ? req.getReachWithinMinutes() : 180
            );
            if (req.getExpiresAt().isBefore(reachDeadline)) {
                reachDeadline = req.getExpiresAt();
            }
            activeCommitment = new RequestDtos.ActiveCommitmentView(
                req.getId(), h.getName(), commitment.getRespondedAt(), reachDeadline
            );
        }
        
        RequestDtos.CooldownView cooldown = null;
        if (p.getLastDonationDate() != null) {
            java.time.LocalDate nextEligible = matching.calculateNextEligibleDate(p);
            java.time.LocalDate today = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"));
            int daysRemaining = (int) java.time.temporal.ChronoUnit.DAYS.between(today, nextEligible);
            if (daysRemaining < 0) daysRemaining = 0;
            cooldown = new RequestDtos.CooldownView(
                p.getLastDonationDate(), nextEligible, daysRemaining
            );
        }
        
        List<String> issues = compatibility.exclusionReasons(p, java.time.LocalDate.now());
        java.time.LocalDate nextEligible = p.getLastDonationDate() == null ? null : matching.calculateNextEligibleDate(p);

        return new RequestDtos.DonorProfileView(
            p.getId(), p.getFullName(), user.getEmail(), user.getPhone(),
            p.getDateOfBirth(), p.getGender(), p.getBloodGroup(), p.getWeightKg(),
            p.isAvailable(), p.isHealthDeclarationOk(), p.isLocationConsent(),
            p.getLatitude(), p.getLongitude(), p.getCity(), p.getAlertRadiusKm(),
            p.getLastDonationDate(), nextEligible, issues.isEmpty(), issues,
            p.getReliabilityScore(), p.getTotalDonations(),
            p.getEmergencyContactName(), p.getEmergencyContactPhone(),
            p.getQuietHoursStart(), p.getQuietHoursEnd(), p.isEmailAlertsEnabled(),
            activeCommitment, cooldown
        );
    }

    @Transactional(readOnly = true)
    public List<RequestDtos.DonationRecordView> donorDonations(Long userId) {
        return donationRecords.findByDonor_IdOrderByDonatedAtDesc(userId)
                .stream()
                .map(dr -> new RequestDtos.DonationRecordView(
                        dr.getId(),
                        dr.getRequest() != null ? dr.getRequest().getId() : null,
                        dr.getRequest() != null && dr.getRequest().getHospital() != null ? dr.getRequest().getHospital().getName() : "Hospital",
                        dr.getUnits(),
                        dr.getDonatedAt(),
                        dr.getNotes()
                ))
                .toList();
    }
}