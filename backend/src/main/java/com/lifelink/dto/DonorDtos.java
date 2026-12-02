package com.lifelink.dto;

import com.lifelink.entity.BloodGroup;
import com.lifelink.entity.Gender;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

/**
 * DTOs for donor profile management.
 * PART B: Backend profile endpoints
 */
public final class DonorDtos {
    private DonorDtos() {
    }

    /**
     * Complete donor profile view including eligibility status
     */
    public record DonorProfileView(
            String email,
            boolean emailVerified,
            String phone,
            String fullName,
            LocalDate dateOfBirth,
            int age,
            Gender gender,
            Double weightKg,
            BloodGroup bloodGroup,
            boolean bloodGroupLocked,
            String city,
            Double latitude,
            Double longitude,
            boolean locationConsent,
            int alertRadiusKm,
            boolean available,
            boolean healthDeclarationOk,
            LocalDate lastDonationDate,
            LocalDate nextEligibleDate,
            Integer daysRemaining,
            boolean eligibleNow,
            List<String> eligibilityIssues,
            String emergencyContactName,
            String emergencyContactPhone,
            LocalTime quietHoursStart,
            LocalTime quietHoursEnd,
            boolean emailAlertsEnabled,
            int reliabilityScore,
            int totalDonations,
            int totalUnitsDonated,
            LocalDateTime memberSince) {
    }

    /**
     * Update profile request - only changed fields are sent
     */
    public record UpdateProfileRequest(
            @Size(min = 2, max = 60, message = "Name must be 2-60 characters") String fullName,
            LocalDate dateOfBirth,
            Gender gender,
            @DecimalMin(value = "30.0", message = "Minimum weight is 30 kg") 
            @DecimalMax(value = "200.0", message = "Maximum weight is 200 kg") Double weightKg,
            BloodGroup bloodGroup,
            Boolean neverDonated,
            LocalDate lastDonationDate,
            @Size(min = 10, max = 10, message = "Phone must be 10 digits") String phone,
            @Size(min = 2, max = 100) String city,
            @Min(5) @Max(50) Integer alertRadiusKm,
            @Size(min = 2, max = 60) String emergencyContactName,
            @Size(min = 10, max = 10) String emergencyContactPhone,
            LocalTime quietHoursStart,
            LocalTime quietHoursEnd,
            Boolean emailAlertsEnabled) {
    }

    /**
     * Confirmed donation record
     */
    public record DonationRecord(
            LocalDate donationDate,
            String hospitalName,
            String city,
            int units) {
    }

    /**
     * Change password request
     */
    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 64) String newPassword) {
    }

    /**
     * Delete account request
     */
    public record DeleteAccountRequest(
            @NotBlank String password) {
    }

    /**
     * Donor data export
     */
    public record DonorDataExport(
            DonorProfileView profile,
            List<DonationRecord> donations,
            List<ResponseExport> responses) {
    }

    /**
     * Response export record
     */
    public record ResponseExport(
            LocalDateTime respondedAt,
            String hospitalName,
            String status,
            String requestStatus,
            LocalDateTime requestExpiresAt) {
    }
}