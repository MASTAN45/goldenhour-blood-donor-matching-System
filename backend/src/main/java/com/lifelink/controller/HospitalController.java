package com.lifelink.controller;

import com.lifelink.dto.HospitalDtos.*;
import com.lifelink.dto.NearbyHospitalDto.*;
import com.lifelink.entity.BloodRequest;
import com.lifelink.repository.BloodRequestRepository;
import com.lifelink.entity.Hospital;
import com.lifelink.entity.HospitalStaffMember;
import com.lifelink.repository.HospitalRepository;
import com.lifelink.repository.HospitalStaffMemberRepository;
import com.lifelink.security.AuthUser;
import com.lifelink.service.AdminService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@RestController
@RequestMapping("/api/v1/hospitals")
@PreAuthorize("hasRole('REQUESTER')")
@RequiredArgsConstructor
public class HospitalController {
    private final HospitalRepository hospitals;
    private final BloodRequestRepository requests;

    /** Nearby verified hospitals with optional open request info (for map view). */
    @GetMapping("/nearby")
    @PreAuthorize("hasAnyRole('DONOR', 'REQUESTER', 'ADMIN')")
    public List<NearbyHospitalView> getNearbyHospitals(
            @RequestParam Double lat,
            @RequestParam Double lng,
            @RequestParam Double radiusKm) {
        
        // Validate parameters
        if (lat == null || lng == null || radiusKm == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "lat, lng, and radiusKm are required");
        }
        if (lat < 8.0 || lat > 37.0 || lng < 68.0 || lng > 97.5) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Coordinates must be within India (lat 8.0-37.0, lon 68.0-97.5)");
        }
        if (radiusKm < 1 || radiusKm > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Radius must be between 1 and 100 km");
        }

        // Bounding box for efficiency
        double latDelta = radiusKm / 111.0;
        double lonDelta = radiusKm / (111.0 * Math.cos(Math.toRadians(lat)));
        
        List<Hospital> nearby = hospitals.findNearbyVerified(
            lat, lng,
            lat - latDelta, lat + latDelta,
            lng - lonDelta, lng + lonDelta,
            radiusKm
        );

        // Find open requests for these hospitals
        List<BloodRequest> openRequests = requests.findOpenRequestsForHospitals(
            nearby.stream().map(h -> h.getUser().getId()).toList()
        );
        
        java.util.Map<Long, BloodRequest> requestByUserId = openRequests.stream()
            .collect(java.util.stream.Collectors.toMap(
                r -> r.getRequester().getId(),
                r -> r,
                (a, b) -> a.getUrgency().ordinal() > b.getUrgency().ordinal() ? a : b
            ));

        return nearby.stream()
            .map(h -> {
                BloodRequest req = requestByUserId.get(h.getUser().getId());
                OpenRequestSummary summary = req != null ? new OpenRequestSummary(
                    req.getBloodGroupNeeded().name(),
                    req.getUnitsNeeded(),
                    req.getUrgency().name()
                ) : null;
                return new NearbyHospitalView(
                    h.getId(),
                    h.getName(),
                    h.getCity(),
                    h.getAddress(),
                    h.getLatitude(),
                    h.getLongitude(),
                    h.is24x7(),
                    summary
                );
            })
            .toList();
    }
    private final HospitalStaffMemberRepository staffMembers;

    /** The signed-in hospital's own full profile. */
    @GetMapping("/me")
    public HospitalProfileView me(@AuthenticationPrincipal AuthUser user) {
        Hospital h = findMyHospital(user.id());
        return toView(h);
    }

    /** Update hospital profile details. */
    @PutMapping("/me/profile")
    @Transactional
    public HospitalProfileView updateProfile(
            @AuthenticationPrincipal AuthUser user,
            @Valid @RequestBody UpdateHospitalProfileRequest req) {
        Hospital h = findMyHospital(user.id());

        // Verification and locked fields check
        if (h.isVerified()) {
            if (req.name() != null && !req.name().isBlank() && !req.name().trim().equalsIgnoreCase(h.getName())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Hospital name, type, and registration number are locked once verified");
            }
            if (req.type() != null && req.type() != h.getType()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Hospital name, type, and registration number are locked once verified");
            }
            if (req.registrationNo() != null && !req.registrationNo().isBlank() && !req.registrationNo().trim().equalsIgnoreCase(h.getRegistrationNo())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Hospital name, type, and registration number are locked once verified");
            }
        } else {
            if (req.name() != null && !req.name().isBlank()) {
                String sanitizedName = com.lifelink.util.TextSanitizer.cleanAndLimit(req.name(), 255);
                String targetCity = (req.city() != null && !req.city().isBlank())
                        ? com.lifelink.util.TextSanitizer.cleanAndLimit(req.city(), 100) : h.getCity();
                if (sanitizedName == null || sanitizedName.isBlank()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hospital name is invalid");
                }
                if (hospitals.existsByNameIgnoreCaseAndCityIgnoreCaseAndIdNot(sanitizedName, targetCity, h.getId())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Hospital with this name already registered in " + targetCity);
                }
                h.setName(sanitizedName);
            }
            if (req.type() != null) {
                h.setType(req.type());
            }
            if (req.registrationNo() != null && !req.registrationNo().isBlank()) {
                String cleanRegNo = com.lifelink.util.TextSanitizer.cleanAndLimit(req.registrationNo(), 100);
                if (cleanRegNo == null || cleanRegNo.isBlank()) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Registration number is invalid");
                }
                if (hospitals.existsByRegistrationNoAndIdNot(cleanRegNo, h.getId())) {
                    throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration number already in use");
                }
                h.setRegistrationNo(cleanRegNo);
            }
        }

        // Coordinates & India bounds check
        if (req.latitude() != null || req.longitude() != null) {
            Double lat = req.latitude() != null ? req.latitude() : h.getLatitude();
            Double lon = req.longitude() != null ? req.longitude() : h.getLongitude();
            if (lat != null && lon != null && (lat < 8.0 || lat > 37.0 || lon < 68.0 || lon > 97.5)) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Coordinates must be within India (lat 8.0-37.0, lon 68.0-97.5)");
            }
            if (req.latitude() != null) h.setLatitude(req.latitude());
            if (req.longitude() != null) h.setLongitude(req.longitude());
        }

        // Phone uniqueness check excluding self
        if (req.phone() != null && !req.phone().isBlank()) {
            String cleanPhone = req.phone().trim();
            if (hospitals.existsByPhoneAndIdNot(cleanPhone, h.getId())) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Phone number is already registered to another hospital");
            }
            h.setPhone(cleanPhone);
        }

        if (req.address() != null && !req.address().isBlank()) {
            h.setAddress(com.lifelink.util.TextSanitizer.cleanAndLimit(req.address(), 1000));
        }
        if (req.city() != null && !req.city().isBlank()) {
            h.setCity(com.lifelink.util.TextSanitizer.cleanAndLimit(req.city(), 100));
        }
        if (req.state() != null) {
            h.setState(com.lifelink.util.TextSanitizer.cleanAndLimit(req.state(), 100));
        }
        if (req.postalCode() != null) {
            h.setPostalCode(com.lifelink.util.TextSanitizer.cleanAndLimit(req.postalCode(), 20));
        }
        if (req.emergencyContact() != null) {
            h.setEmergencyContact(com.lifelink.util.TextSanitizer.cleanAndLimit(req.emergencyContact(), 100));
        }
        if (req.is24x7() != null) {
            h.set24x7(req.is24x7());
        }
        if (req.bloodBankPhone() != null) {
            h.setBloodBankPhone(com.lifelink.util.TextSanitizer.cleanAndLimit(req.bloodBankPhone(), 20));
        }
        if (req.quietHoursStart() != null) {
            h.setQuietHoursStart(req.quietHoursStart());
        }
        if (req.quietHoursEnd() != null) {
            h.setQuietHoursEnd(req.quietHoursEnd());
        }

        Hospital saved = hospitals.save(h);
        return toView(saved);
    }

    /** Get staff / contact person details (List of members). */
    @GetMapping("/me/staff")
    public List<HospitalStaffMemberView> getStaffMembers(@AuthenticationPrincipal AuthUser user) {
        Hospital h = findMyHospital(user.id());
        List<HospitalStaffMember> list = staffMembers.findByHospital_IdOrderByIdAsc(h.getId());
        if (list.isEmpty() && h.getStaffName() != null && !h.getStaffName().isBlank()) {
            HospitalStaffMember initial = HospitalStaffMember.builder()
                    .hospital(h)
                    .name(h.getStaffName())
                    .role(h.getStaffRole() != null ? h.getStaffRole() : "Primary Coordinator")
                    .phone(h.getStaffPhone() != null ? h.getStaffPhone() : h.getPhone())
                    .email(h.getStaffEmail())
                    .build();
            list = List.of(staffMembers.save(initial));
        }
        return list.stream().map(this::toStaffMemberView).toList();
    }

    /** Add a staff member (up to 20). */
    @PostMapping("/me/staff")
    @ResponseStatus(HttpStatus.CREATED)
    @Transactional
    public HospitalStaffMemberView addStaffMember(
            @AuthenticationPrincipal AuthUser user,
            @Valid @RequestBody CreateStaffMemberRequest req) {
        Hospital h = findMyHospital(user.id());
        if (staffMembers.countByHospital_Id(h.getId()) >= 20) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Hospital can have at most 20 staff members");
        }
        HospitalStaffMember m = HospitalStaffMember.builder()
                .hospital(h)
                .name(com.lifelink.util.TextSanitizer.cleanAndLimit(req.name(), 255))
                .role(com.lifelink.util.TextSanitizer.cleanAndLimit(req.role(), 100))
                .phone(req.phone().trim())
                .email(req.email() != null && !req.email().isBlank() ? req.email().trim() : null)
                .build();
        HospitalStaffMember saved = staffMembers.save(m);
        if (h.getStaffName() == null || h.getStaffName().isBlank()) {
            h.setStaffName(saved.getName());
            h.setStaffRole(saved.getRole());
            h.setStaffPhone(saved.getPhone());
            h.setStaffEmail(saved.getEmail());
            hospitals.save(h);
        }
        return toStaffMemberView(saved);
    }

    /** Update a staff member by id. */
    @PutMapping("/me/staff/{id}")
    @Transactional
    public HospitalStaffMemberView updateStaffMember(
            @AuthenticationPrincipal AuthUser user,
            @PathVariable Long id,
            @Valid @RequestBody UpdateStaffMemberRequest req) {
        Hospital h = findMyHospital(user.id());
        HospitalStaffMember m = staffMembers.findByIdAndHospital_Id(id, h.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Staff member not found"));
        if (req.name() != null && !req.name().isBlank()) m.setName(com.lifelink.util.TextSanitizer.cleanAndLimit(req.name(), 255));
        if (req.role() != null && !req.role().isBlank()) m.setRole(com.lifelink.util.TextSanitizer.cleanAndLimit(req.role(), 100));
        if (req.phone() != null && !req.phone().isBlank()) m.setPhone(req.phone().trim());
        if (req.email() != null) m.setEmail(req.email().trim().isEmpty() ? null : req.email().trim());
        HospitalStaffMember saved = staffMembers.save(m);
        return toStaffMemberView(saved);
    }

    /** Delete a staff member by id. */
    @DeleteMapping("/me/staff/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    public void deleteStaffMember(
            @AuthenticationPrincipal AuthUser user,
            @PathVariable Long id) {
        Hospital h = findMyHospital(user.id());
        HospitalStaffMember m = staffMembers.findByIdAndHospital_Id(id, h.getId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Staff member not found"));
        staffMembers.delete(m);
    }

    /** Backward compatible update for single staff member payload. */
    @PutMapping("/me/staff")
    @Transactional
    public HospitalStaffView updateStaff(
            @AuthenticationPrincipal AuthUser user,
            @Valid @RequestBody HospitalStaffRequest req) {
        Hospital h = findMyHospital(user.id());
        h.setStaffName(req.staffName() != null ? com.lifelink.util.TextSanitizer.cleanAndLimit(req.staffName(), 255) : null);
        h.setStaffRole(req.staffRole() != null ? com.lifelink.util.TextSanitizer.cleanAndLimit(req.staffRole(), 100) : null);
        h.setStaffPhone(req.staffPhone() != null ? req.staffPhone().trim() : null);
        h.setStaffEmail(req.staffEmail() != null ? req.staffEmail().trim() : null);
        Hospital saved = hospitals.save(h);
        return new HospitalStaffView(
                saved.getStaffName(),
                saved.getStaffRole(),
                saved.getStaffPhone(),
                saved.getStaffEmail()
        );
    }

    /** Get notification and dispatch settings. */
    @GetMapping("/me/settings")
    public HospitalSettingsView getSettings(@AuthenticationPrincipal AuthUser user) {
        Hospital h = findMyHospital(user.id());
        return new HospitalSettingsView(
                h.isNotifyDonorAccepted(),
                h.isNotifyRequestFilled(),
                h.isNotifyExpiringSoon(),
                h.getDefaultUrgency() != null ? h.getDefaultUrgency() : "URGENT",
                h.getQuietHoursStart(),
                h.getQuietHoursEnd()
        );
    }

    /** Update notification and dispatch settings. */
    @PutMapping("/me/settings")
    @Transactional
    public HospitalSettingsView updateSettings(
            @AuthenticationPrincipal AuthUser user,
            @Valid @RequestBody HospitalSettingsRequest req) {
        Hospital h = findMyHospital(user.id());
        if (req.notifyDonorAccepted() != null) {
            h.setNotifyDonorAccepted(req.notifyDonorAccepted());
        }
        if (req.notifyRequestFilled() != null) {
            h.setNotifyRequestFilled(req.notifyRequestFilled());
        }
        if (req.notifyExpiringSoon() != null) {
            h.setNotifyExpiringSoon(req.notifyExpiringSoon());
        }
        if (req.defaultUrgency() != null) {
            h.setDefaultUrgency(req.defaultUrgency());
        }
        if (req.quietHoursStart() != null) {
            h.setQuietHoursStart(req.quietHoursStart());
        }
        if (req.quietHoursEnd() != null) {
            h.setQuietHoursEnd(req.quietHoursEnd());
        }
        Hospital saved = hospitals.save(h);
        return new HospitalSettingsView(
                saved.isNotifyDonorAccepted(),
                saved.isNotifyRequestFilled(),
                saved.isNotifyExpiringSoon(),
                saved.getDefaultUrgency() != null ? saved.getDefaultUrgency() : "URGENT",
                saved.getQuietHoursStart(),
                saved.getQuietHoursEnd()
        );
    }

    private Hospital findMyHospital(Long userId) {
        return hospitals.findFirstByUser_Id(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Hospital profile not found"));
    }

    private HospitalProfileView toView(Hospital h) {
        return new HospitalProfileView(
                h.getId(),
                h.getName(),
                h.getType(),
                h.getRegistrationNo(),
                h.getAddress(),
                h.getCity(),
                h.getState(),
                h.getPostalCode(),
                h.getCountry(),
                h.getLatitude(),
                h.getLongitude(),
                h.getPhone(),
                h.getEmergencyContact(),
                h.is24x7(),
                h.getBloodBankPhone(),
                h.isVerified(),
                AdminService.statusOf(h),
                h.getRejectionReason(),
                h.getCreatedAt(),
                h.getStaffName(),
                h.getStaffRole(),
                h.getStaffPhone(),
                h.getStaffEmail(),
                h.isNotifyDonorAccepted(),
                h.isNotifyRequestFilled(),
                h.isNotifyExpiringSoon(),
                h.getDefaultUrgency() != null ? h.getDefaultUrgency() : "URGENT",
                h.getQuietHoursStart(),
                h.getQuietHoursEnd()
        );
    }

    private HospitalStaffMemberView toStaffMemberView(HospitalStaffMember m) {
        return new HospitalStaffMemberView(
                m.getId(),
                m.getName(),
                m.getRole(),
                m.getPhone(),
                m.getEmail(),
                m.getCreatedAt()
        );
    }
}