package com.lifelink.service;

import com.lifelink.dto.DonorDtos;
import com.lifelink.entity.*;
import com.lifelink.exception.FieldErrorsException;
import com.lifelink.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.Period;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * PART B: Donor profile management service
 */
@Service
@RequiredArgsConstructor
public class DonorProfileService {
    private final DonorProfileRepository donorProfiles;
    private final UserRepository users;
    private final DonorResponseRepository donorResponses;
    private final DonationRecordRepository donationRecords;
    private final RefreshTokenRepository refreshTokens;
    private final PasswordEncoder passwordEncoder;
    private final CompatibilityService compatibility;

    @Transactional(readOnly = true)
    public DonorDtos.DonorProfileView getProfile(Long userId) {
        DonorProfile p = donorProfiles.findByUser_Id(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile not found"));
        User u = p.getUser();

        int age = Period.between(p.getDateOfBirth(), LocalDate.now()).getYears();
        
        // Check if blood group is locked (has any confirmed donation)
        boolean bloodGroupLocked = donationRecords.existsByDonor_Id(userId);

        // Calculate eligibility
        List<String> issues = compatibility.exclusionReasons(p, LocalDate.now());
        boolean eligibleNow = issues.isEmpty();

        // Next eligible date
        LocalDate nextEligible = null;
        Integer daysRemaining = null;
        if (p.getLastDonationDate() != null) {
            int cooldownDays = p.getGender() == Gender.MALE ? 90 : 120;
            nextEligible = p.getLastDonationDate().plusDays(cooldownDays);
            if (nextEligible.isAfter(LocalDate.now())) {
                daysRemaining = (int) ChronoUnit.DAYS.between(LocalDate.now(), nextEligible);
            }
        }

        return new DonorDtos.DonorProfileView(
                u.getEmail(),
                u.isEmailVerified(),
                u.getPhone(),
                p.getFullName(),
                p.getDateOfBirth(),
                age,
                p.getGender(),
                p.getWeightKg(),
                p.getBloodGroup(),
                bloodGroupLocked,
                p.getCity(),
                p.getLatitude(),
                p.getLongitude(),
                p.isLocationConsent(),
                p.getAlertRadiusKm(),
                p.isAvailable(),
                p.isHealthDeclarationOk(),
                p.getLastDonationDate(),
                nextEligible,
                daysRemaining,
                eligibleNow,
                issues,
                p.getEmergencyContactName(),
                p.getEmergencyContactPhone(),
                p.getQuietHoursStart(),
                p.getQuietHoursEnd(),
                p.isEmailAlertsEnabled(),
                p.getReliabilityScore(),
                p.getTotalDonations(),
                p.getTotalUnitsDonated(),
                p.getCreatedAt()
        );
    }

    @Transactional
    public DonorDtos.DonorProfileView updateProfile(Long userId, DonorDtos.UpdateProfileRequest req) {
        DonorProfile p = donorProfiles.findByUser_Id(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile not found"));
        User u = p.getUser();
        
        Map<String, String> errors = new HashMap<>();

        // Validate and update name
        if (req.fullName() != null) {
            String name = com.lifelink.util.TextSanitizer.cleanAndLimit(req.fullName(), 60);
            if (name == null || name.length() < 2 || name.length() > 60) {
                errors.put("fullName", "Name must be 2-60 characters");
            } else if (!name.matches("^[\\p{L}][\\p{L} .'-]*$")) {
                errors.put("fullName", "Name can only contain letters, spaces, dots, apostrophes and hyphens");
            } else {
                p.setFullName(name);
            }
        }

        // Validate and update DOB
        if (req.dateOfBirth() != null) {
            int age = Period.between(req.dateOfBirth(), LocalDate.now()).getYears();
            if (age < 18) {
                errors.put("dateOfBirth", "You must be at least 18 years old");
            } else if (age > 65) {
                errors.put("dateOfBirth", "Maximum age for donors is 65 years");
            } else {
                p.setDateOfBirth(req.dateOfBirth());
            }
        }

        // Update gender
        if (req.gender() != null) {
            p.setGender(req.gender());
        }

        // Validate and update weight
        if (req.weightKg() != null) {
            if (req.weightKg() < 30 || req.weightKg() > 200) {
                errors.put("weightKg", "Weight must be between 30 and 200 kg");
            } else {
                p.setWeightKg(req.weightKg());
            }
        }

        // Validate and update blood group (check lock)
        if (req.bloodGroup() != null && req.bloodGroup() != p.getBloodGroup()) {
            boolean locked = donationRecords.existsByDonor_Id(userId);
            if (locked) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "Blood group cannot be changed after a confirmed donation");
            }
            p.setBloodGroup(req.bloodGroup());
        }

        // Validate and update phone (only if changed)
        if (req.phone() != null && !req.phone().equals(u.getPhone())) {
            String phone = req.phone().trim();
            if (!phone.matches("^[6-9]\\d{9}$")) {
                errors.put("phone", "Phone must be a valid 10-digit Indian mobile number");
            } else {
                // Check uniqueness
                if (users.existsByPhone(phone)) {
                    errors.put("phone", "This mobile number is already registered");
                } else {
                    u.setPhone(phone);
                    users.save(u);
                }
            }
        }

        // Update city
        if (req.city() != null) {
            p.setCity(com.lifelink.util.TextSanitizer.cleanAndLimit(req.city(), 100));
        }

        // Update last donation
        if (req.neverDonated() != null && req.neverDonated()) {
            p.setLastDonationDate(null);
        } else if (req.lastDonationDate() != null) {
            if (req.lastDonationDate().isAfter(LocalDate.now())) {
                errors.put("lastDonationDate", "Date cannot be in the future");
            } else if (p.getDateOfBirth() != null) {
                LocalDate eighteenthBirthday = p.getDateOfBirth().plusYears(18);
                if (req.lastDonationDate().isBefore(eighteenthBirthday)) {
                    errors.put("lastDonationDate", "Date cannot be before you turned 18");
                }
            }
            
            if (!errors.containsKey("lastDonationDate")) {
                p.setLastDonationDate(req.lastDonationDate());
            }
        }

        // Update alert radius
        if (req.alertRadiusKm() != null) {
            if (req.alertRadiusKm() < 5 || req.alertRadiusKm() > 50) {
                errors.put("alertRadiusKm", "Alert radius must be between 5 and 50 km");
            } else {
                p.setAlertRadiusKm(req.alertRadiusKm());
            }
        }

        // Update emergency contact (both or neither)
        if (req.emergencyContactName() != null || req.emergencyContactPhone() != null) {
            String name = req.emergencyContactName();
            String phone = req.emergencyContactPhone();
            
            if ((name != null && phone == null) || (name == null && phone != null)) {
                errors.put("emergencyContact", "Both name and phone are required");
            } else if (name != null && phone != null) {
                String cleanedName = com.lifelink.util.TextSanitizer.cleanAndLimit(name, 60);
                if (cleanedName == null || cleanedName.length() < 2) {
                    errors.put("emergencyContactName", "Name must be at least 2 characters");
                } else if (!phone.matches("^[6-9]\\d{9}$")) {
                    errors.put("emergencyContactPhone", "Phone must be a valid 10-digit mobile number");
                } else {
                    p.setEmergencyContactName(cleanedName);
                    p.setEmergencyContactPhone(phone.trim());
                }
            }
        }

        // Update quiet hours
        if (req.quietHoursStart() != null) {
            p.setQuietHoursStart(req.quietHoursStart());
        }
        if (req.quietHoursEnd() != null) {
            p.setQuietHoursEnd(req.quietHoursEnd());
        }

        // Update email alerts
        if (req.emailAlertsEnabled() != null) {
            p.setEmailAlertsEnabled(req.emailAlertsEnabled());
        }

        if (!errors.isEmpty()) {
            throw new FieldErrorsException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "Please correct the highlighted fields", errors);
        }

        donorProfiles.save(p);
        return getProfile(userId);
    }

    @Transactional(readOnly = true)
    public List<DonorDtos.DonationRecord> getDonations(Long userId) {
        return donationRecords.findByDonor_IdOrderByDonatedAtDesc(userId)
                .stream()
                .map(record -> new DonorDtos.DonationRecord(
                        record.getDonatedAt().toLocalDate(),
                        record.getRequest().getHospital().getName(),
                        record.getRequest().getHospital().getCity(),
                        record.getUnits()
                ))
                .collect(Collectors.toList());
    }

    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        User u = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        
        if (!passwordEncoder.matches(currentPassword, u.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Current password is incorrect");
        }

        // Validate new password (basic check - full validation in auth)
        if (newPassword.length() < 8 || newPassword.length() > 64) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Password must be 8-64 characters");
        }

        u.setPasswordHash(passwordEncoder.encode(newPassword));
        users.save(u);

        // Revoke all other refresh tokens
        // Revoke all tokens - done by re-issuing // Will delete all since we don't have current token
    }

    @Transactional(readOnly = true)
    public DonorDtos.DonorDataExport exportData(Long userId) {
        DonorProfile p = donorProfiles.findByUser_Id(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile not found"));

        DonorDtos.DonorProfileView profile = getProfile(userId);
        List<DonorDtos.DonationRecord> donations = getDonations(userId);
        
        List<DonorDtos.ResponseExport> responses = donorResponses.findByDonor_IdOrderByIdDesc(userId)
                .stream()
                .map(resp -> new DonorDtos.ResponseExport(
                        resp.getCreatedAt(),
                        resp.getRequest().getHospital().getName(),
                        resp.getStatus().name(),
                        resp.getRequest().getStatus().name(),
                        resp.getRequest().getExpiresAt()
                ))
                .collect(Collectors.toList());

        return new DonorDtos.DonorDataExport(profile, donations, responses);
    }

    @Transactional
    public void deleteAccount(Long userId, String password) {
        User u = users.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        DonorProfile p = donorProfiles.findByUser_Id(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile not found"));

        // Verify password
        if (!passwordEncoder.matches(password, u.getPasswordHash())) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Password is incorrect");
        }

        // Check for active commitments
        boolean hasActive = donorResponses.existsByDonor_IdAndStatusIn(userId,
                List.of(DonorResponseStatus.ACCEPTED, DonorResponseStatus.CONFIRMED_DONATED)
        );
        if (hasActive) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot delete account with active donation commitments");
        }

        // Anonymize
        u.setEnabled(false);
        u.setEmail("deleted" + userId + "@deleted.local");
        u.setPhone("0000000000");
        u.setEmailVerified(false);
        users.save(u);

        p.setFullName("Deleted donor");
        p.setLatitude(null);
        p.setLongitude(null);
        p.setCity(null);
        p.setLocationConsent(false);
        p.setEmergencyContactName(null);
        p.setEmergencyContactPhone(null);
        donorProfiles.save(p);

        // Tokens will be invalid after user disabled
    }
}