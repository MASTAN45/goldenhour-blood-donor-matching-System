package com.lifelink.dto;

import com.lifelink.entity.*;
import jakarta.validation.constraints.*;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

public final class RequestDtos {
    private RequestDtos() {
    }

    public record CreateRequest(
            @NotNull BloodGroup bloodGroup,
            @Min(1) @Max(10) int units,
            @NotNull Urgency urgency,
            @NotBlank @Size(max = 100) String patientName,
            BloodComponent component,
            @Size(max = 500) String notes,
            Double latitude,
            Double longitude,
            @Min(15) @Max(720) Integer reachWithinMinutes) {
    }

    /** What a donor sees: a request they were alerted about, with their own distance. */
    public record NearbyView(
            Long requestId,
            String hospitalName,
            String hospitalCity,
            Double hospitalLatitude,
            Double hospitalLongitude,
            BloodGroup bloodGroup,
            int unitsNeeded,
            int unitsAccepted,
            Urgency urgency,
            RequestStatus status,
            LocalDateTime expiresAt,
            Double distanceKm,
            DonorResponseStatus myStatus,
            String matchType,
            boolean actionable,
            String blockedReason) {
    }

    public record ActiveCommitmentView(
            Long requestId,
            String hospitalName,
            LocalDateTime acceptedAt,
            LocalDateTime reachDeadline) {
    }

    public record CooldownView(
            LocalDate lastDonationDate,
            LocalDate nextEligibleDate,
            int daysRemaining) {
    }

    public record DonorProfileView(
            Long id,
            String fullName,
            String email,
            String phone,
            LocalDate dateOfBirth,
            Gender gender,
            BloodGroup bloodGroup,
            Double weightKg,
            boolean available,
            boolean healthDeclarationOk,
            boolean locationConsent,
            Double latitude,
            Double longitude,
            String city,
            int alertRadiusKm,
            LocalDate lastDonationDate,
            LocalDate nextEligibleDate,
            boolean eligibleNow,
            List<String> eligibilityIssues,
            int reliabilityScore,
            int totalDonations,
            String emergencyContactName,
            String emergencyContactPhone,
            LocalTime quietHoursStart,
            LocalTime quietHoursEnd,
            boolean emailAlertsEnabled,
            ActiveCommitmentView activeCommitment,
            CooldownView cooldown) {
    }

    public record UpdateDonorProfileRequest(
            @Size(min = 2, max = 60, message = "Name must be 2-60 characters") String fullName,
            @Pattern(regexp = "^[0-9+\\- ]{8,20}$|^$", message = "Invalid phone number") String phone,
            @Past LocalDate dateOfBirth,
            Gender gender,
            BloodGroup bloodGroup,
            @DecimalMin(value = "30.0", message = "Minimum weight is 30 kg")
            @DecimalMax(value = "200.0", message = "Maximum weight is 200 kg") Double weightKg,
            @Size(min = 2, max = 60) String emergencyContactName,
            @Pattern(regexp = "^[0-9+\\- ]{8,20}$|^$", message = "Invalid phone number") String emergencyContactPhone,
            @Min(5) @Max(50) Integer alertRadiusKm,
            @PastOrPresent LocalDate lastDonationDate) {
    }

    public record DonorSettingsView(
            boolean available,
            boolean emailAlertsEnabled,
            int alertRadiusKm,
            LocalTime quietHoursStart,
            LocalTime quietHoursEnd,
            String emergencyContactName,
            String emergencyContactPhone) {
    }

    public record UpdateDonorSettingsRequest(
            Boolean available,
            Boolean emailAlertsEnabled,
            @Min(5) @Max(50) Integer alertRadiusKm,
            LocalTime quietHoursStart,
            LocalTime quietHoursEnd,
            @Size(min = 2, max = 60) String emergencyContactName,
            @Pattern(regexp = "^[0-9+\\- ]{8,20}$|^$", message = "Invalid phone number") String emergencyContactPhone) {
    }

    public record DonationRecordView(
            Long id,
            Long requestId,
            String hospitalName,
            int units,
            LocalDateTime donatedAt,
            String notes) {
    }

    public record DonorResponseView(
            Long responseId,
            Long requestId,
            String hospitalName,
            BloodGroup bloodGroup,
            Urgency urgency,
            DonorResponseStatus status,
            Double distanceKm,
            LocalDateTime respondedAt,
            RequestStatus requestStatus,
            LocalDateTime expiresAt) {
    }

    /** What a hospital sees as a summary of its own request. */
    public record MineView(Long id, BloodGroup bloodGroup, int unitsNeeded, int unitsAccepted, Urgency urgency,
                           RequestStatus status, LocalDateTime expiresAt, int currentRadiusKm,
                           int donorsNotified, long accepted, long declined) {
    }

    /** Donor name and phone are revealed only after the donor accepted. */
    public record ResponseView(Long responseId, String donorLabel, BloodGroup bloodGroup, DonorResponseStatus status,
                               Double distanceKm, String donorName, String donorPhone) {
    }

    public record TrackerView(MineView summary, List<ResponseView> responses) {
    }
}