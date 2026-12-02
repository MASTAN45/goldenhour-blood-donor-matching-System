package com.lifelink.controller;

import com.lifelink.dto.RequestDtos;
import com.lifelink.entity.*;
import com.lifelink.repository.DonorProfileRepository;
import com.lifelink.repository.UserRepository;
import com.lifelink.repository.DonationRecordRepository;
import com.lifelink.repository.AuditLogRepository;
import com.lifelink.security.AuthUser;
import com.lifelink.service.CompatibilityService;
import com.lifelink.service.GeoService;
import com.lifelink.service.MatchingService;
import com.lifelink.service.RequestService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/api/v1/donors")
@PreAuthorize("hasRole('DONOR')")
@RequiredArgsConstructor
public class DonorController {
    private final DonorProfileRepository donors;
    private final UserRepository users;
    private final DonationRecordRepository donationRecords;
    private final AuditLogRepository auditLogs;
    private final GeoService geo;
    private final CompatibilityService compatibility;
    private final MatchingService matching;
    private final RequestService requestService;

    /** eligibilityIssues explains exactly why the donor would not receive alerts (empty = eligible). */
    public record DonorView(String fullName, LocalDate dateOfBirth, Gender gender, Double weightKg,
                            BloodGroup bloodGroup, boolean available, boolean healthDeclarationOk,
                            boolean locationConsent, Double latitude, Double longitude, int alertRadiusKm,
                            LocalDate lastDonationDate, LocalDate nextEligibleDate, boolean eligibleNow,
                            List<String> eligibilityIssues, int reliabilityScore,
                            String emergencyContactName, String emergencyContactPhone) {
    }

    public record LocationRequest(@NotNull Double latitude, @NotNull Double longitude) {
    }

    public record AvailabilityRequest(@NotNull Boolean available) {
    }

    /** A null date means "never donated". */
    public record LastDonationRequest(@PastOrPresent LocalDate lastDonationDate) {
    }

    public record HealthRequest(@NotNull Boolean accepted) {
    }

    public record AlertRadiusRequest(@Min(5) @Max(50) int radiusKm) {
    }

    @GetMapping("/me/profile")
    public RequestDtos.DonorProfileView profile(@AuthenticationPrincipal AuthUser user) {
        return requestService.getDonorProfileView(user.id());
    }

    @PutMapping("/me/profile")
    @Transactional
    public RequestDtos.DonorProfileView updateProfile(
            @AuthenticationPrincipal AuthUser user,
            @Valid @RequestBody RequestDtos.UpdateDonorProfileRequest req) {
        DonorProfile p = profile(user.id());
        User u = users.findById(user.id())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        if (req.fullName() != null && !req.fullName().isBlank()) {
            String sanitizedName = com.lifelink.util.TextSanitizer.cleanAndLimit(req.fullName(), 60);
            if (sanitizedName == null || sanitizedName.isBlank()) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Full name is invalid");
            }
            p.setFullName(sanitizedName);
        }

        if (req.phone() != null && !req.phone().isBlank()) {
            String cleanPhone = req.phone().trim();
            users.findByPhone(cleanPhone)
                    .filter(existing -> !existing.getId().equals(user.id()))
                    .ifPresent(existing -> {
                        throw new ResponseStatusException(HttpStatus.CONFLICT, "Mobile number is already registered by another account");
                    });
            u.setPhone(cleanPhone);
            users.save(u);
        }

        if (req.dateOfBirth() != null) {
            int age = java.time.Period.between(req.dateOfBirth(), LocalDate.now()).getYears();
            if (age < 18 || age > 65) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Age must be between 18 and 65 years");
            }
            p.setDateOfBirth(req.dateOfBirth());
        }

        if (req.gender() != null) {
            p.setGender(req.gender());
        }

        if (req.weightKg() != null) {
            if (req.weightKg() < 30.0 || req.weightKg() > 200.0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Weight must be between 30 and 200 kg");
            }
            p.setWeightKg(req.weightKg());
        }

        // Emergency contact: both or neither rule
        String eName = req.emergencyContactName() != null
                ? com.lifelink.util.TextSanitizer.cleanAndLimit(req.emergencyContactName(), 60) : null;
        String ePhone = req.emergencyContactPhone() != null ? req.emergencyContactPhone().trim() : null;
        if (eName != null && eName.isEmpty()) eName = null;
        if (ePhone != null && ePhone.isEmpty()) ePhone = null;

        if ((eName != null && ePhone == null) || (eName == null && ePhone != null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Emergency contact name and phone must both be provided, or both left blank");
        }
        if (req.emergencyContactName() != null || req.emergencyContactPhone() != null) {
            p.setEmergencyContactName(eName);
            p.setEmergencyContactPhone(ePhone);
        }

        // Blood group locking rule: locked once first confirmed donation recorded
        if (req.bloodGroup() != null && req.bloodGroup() != p.getBloodGroup()) {
            long confirmedCount = donationRecords.countByDonor_Id(user.id());
            if (confirmedCount > 0) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Blood group is locked after first confirmed donation");
            }
            p.setBloodGroup(req.bloodGroup());
        }

        // Last donation date rule
        if (req.lastDonationDate() != null) {
            if (req.lastDonationDate().isAfter(LocalDate.now())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Last donation date cannot be in the future");
            }
            if (p.getDateOfBirth() != null && req.lastDonationDate().isBefore(p.getDateOfBirth().plusYears(18))) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Last donation date cannot be before your 18th birthday");
            }
            Optional<LocalDate> latestDonated = donationRecords.findLatestDonationDate(user.id());
            if (latestDonated.isPresent() && req.lastDonationDate().isBefore(latestDonated.get())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Last donation date cannot be earlier than your latest confirmed donation");
            }
            p.setLastDonationDate(req.lastDonationDate());
        }

        if (req.alertRadiusKm() != null) {
            if (req.alertRadiusKm() < 5 || req.alertRadiusKm() > 50) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Alert radius must be between 5 and 50 km");
            }
            p.setAlertRadiusKm(req.alertRadiusKm());
        }

        DonorProfile saved = donors.save(p);

        auditLogs.save(com.lifelink.entity.AuditLog.builder()
                .actor(u)
                .action("DONOR_PROFILE_UPDATED")
                .entity("DonorProfile")
                .entityId(saved.getId())
                .detailsJson("{\"updatedFields\":\"profile\"}")
                .build());

        matching.catchUpForDonor(user.id());
        return requestService.getDonorProfileView(user.id());
    }

    @GetMapping("/me/donations")
    public List<RequestDtos.DonationRecordView> myDonations(@AuthenticationPrincipal AuthUser user) {
        return requestService.donorDonations(user.id());
    }

    @GetMapping("/me/settings")
    public RequestDtos.DonorSettingsView getSettings(@AuthenticationPrincipal AuthUser user) {
        DonorProfile p = profile(user.id());
        return new RequestDtos.DonorSettingsView(
                p.isAvailable(),
                p.isEmailAlertsEnabled(),
                p.getAlertRadiusKm(),
                p.getQuietHoursStart(),
                p.getQuietHoursEnd(),
                p.getEmergencyContactName(),
                p.getEmergencyContactPhone()
        );
    }

    @PutMapping("/me/settings")
    @Transactional
    public RequestDtos.DonorSettingsView updateSettings(
            @AuthenticationPrincipal AuthUser user,
            @Valid @RequestBody RequestDtos.UpdateDonorSettingsRequest req) {
        DonorProfile p = profile(user.id());
        if (req.available() != null) p.setAvailable(req.available());
        if (req.emailAlertsEnabled() != null) p.setEmailAlertsEnabled(req.emailAlertsEnabled());
        if (req.alertRadiusKm() != null) {
            if (req.alertRadiusKm() < 5 || req.alertRadiusKm() > 50) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Alert radius must be between 5 and 50 km");
            }
            p.setAlertRadiusKm(req.alertRadiusKm());
        }
        if (req.quietHoursStart() != null) p.setQuietHoursStart(req.quietHoursStart());
        if (req.quietHoursEnd() != null) p.setQuietHoursEnd(req.quietHoursEnd());

        String eName = req.emergencyContactName() != null
                ? com.lifelink.util.TextSanitizer.cleanAndLimit(req.emergencyContactName(), 60) : null;
        String ePhone = req.emergencyContactPhone() != null ? req.emergencyContactPhone().trim() : null;
        if (eName != null && eName.isEmpty()) eName = null;
        if (ePhone != null && ePhone.isEmpty()) ePhone = null;

        if ((eName != null && ePhone == null) || (eName == null && ePhone != null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Emergency contact name and phone must both be provided, or both left blank");
        }
        if (req.emergencyContactName() != null || req.emergencyContactPhone() != null) {
            p.setEmergencyContactName(eName);
            p.setEmergencyContactPhone(ePhone);
        }

        DonorProfile saved = donors.save(p);
        matching.catchUpForDonor(user.id());
        return new RequestDtos.DonorSettingsView(
                saved.isAvailable(),
                saved.isEmailAlertsEnabled(),
                saved.getAlertRadiusKm(),
                saved.getQuietHoursStart(),
                saved.getQuietHoursEnd(),
                saved.getEmergencyContactName(),
                saved.getEmergencyContactPhone()
        );
    }
    @GetMapping("/me")
    public DonorView me(@AuthenticationPrincipal AuthUser user) {
        return view(profile(user.id()));
    }

    @PutMapping("/me/location")
    public DonorView location(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody LocationRequest body) {
        if (!geo.isValidIndiaCoordinate(body.latitude(), body.longitude())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Coordinates must be within India (lat 5-40, lon 65-100)");
        }
        DonorProfile p = profile(user.id());
        p.setLatitude(body.latitude());
        p.setLongitude(body.longitude());
        p.setLocationConsent(true);
        LocalDateTime now = LocalDateTime.now();
        p.setLocationUpdatedAt(now);
        if (p.getLocationConsentAt() == null) {
            p.setLocationConsentAt(now);
        }
        DonorProfile saved = donors.save(p);
        matching.catchUpForDonor(user.id());
        return view(saved);
    }

    @PutMapping("/me/availability")
    public DonorView availability(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody AvailabilityRequest body) {
        DonorProfile p = profile(user.id());
        p.setAvailable(body.available());
        DonorProfile saved = donors.save(p);
        matching.catchUpForDonor(user.id());
        return view(saved);
    }

    @PutMapping("/me/last-donation")
    public DonorView lastDonation(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody LastDonationRequest body) {
        DonorProfile p = profile(user.id());
        p.setLastDonationDate(body.lastDonationDate());
        DonorProfile saved = donors.save(p);
        matching.catchUpForDonor(user.id());
        return view(saved);
    }

    @PutMapping("/me/health-declaration")
    public DonorView health(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody HealthRequest body) {
        DonorProfile p = profile(user.id());
        p.setHealthDeclarationOk(body.accepted());
        if (body.accepted() && p.getHealthConsentAt() == null) {
            p.setHealthConsentAt(LocalDateTime.now());
        }
        DonorProfile saved = donors.save(p);
        matching.catchUpForDonor(user.id());
        return view(saved);
    }

    @PutMapping("/me/alert-radius")
    public DonorView updateAlertRadius(@AuthenticationPrincipal AuthUser user, @Valid @RequestBody AlertRadiusRequest body) {
        if (body.radiusKm() < 5 || body.radiusKm() > 50) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Alert radius must be between 5 and 50 km");
        }
        DonorProfile p = profile(user.id());
        p.setAlertRadiusKm(body.radiusKm());
        DonorProfile saved = donors.save(p);
        return view(saved);
    }

    @GetMapping("/me/responses")
    public List<RequestDtos.DonorResponseView> myResponses(@AuthenticationPrincipal AuthUser user) {
        return requestService.donorResponses(user.id());
    }

    private DonorProfile profile(Long userId) {
        return donors.findByUser_Id(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Donor profile not found"));
    }

    private DonorView view(DonorProfile p) {
        List<String> issues = compatibility.exclusionReasons(p, LocalDate.now());
        int cooldown = p.getGender() == Gender.FEMALE ? 120 : 90;
        LocalDate next = p.getLastDonationDate() == null ? null : p.getLastDonationDate().plusDays(cooldown);
        return new DonorView(p.getFullName(), p.getDateOfBirth(), p.getGender(), p.getWeightKg(),
                p.getBloodGroup(), p.isAvailable(), p.isHealthDeclarationOk(),
                p.isLocationConsent(), p.getLatitude(), p.getLongitude(), p.getAlertRadiusKm(),
                p.getLastDonationDate(), next, issues.isEmpty(), issues, p.getReliabilityScore(),
                p.getEmergencyContactName(), p.getEmergencyContactPhone());
    }
}