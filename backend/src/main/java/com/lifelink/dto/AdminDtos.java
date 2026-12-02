package com.lifelink.dto;

import com.lifelink.entity.BloodComponent;
import com.lifelink.entity.BloodGroup;
import com.lifelink.entity.DonorResponseStatus;
import com.lifelink.entity.Gender;
import com.lifelink.entity.HospitalType;
import com.lifelink.entity.RequestStatus;
import com.lifelink.entity.Urgency;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public final class AdminDtos {
    private AdminDtos() {
    }

    /** status is PENDING, VERIFIED, REJECTED, or SUSPENDED. */
    public record HospitalAdminView(Long id, Long userId, String email, String name, String registrationNo,
                                    String address, String city, String state, String phone, String emergencyContact,
                                    Double latitude, Double longitude, String status, String rejectionReason,
                                    LocalDateTime createdAt, String adminNotes, Boolean enabled) {
        public HospitalAdminView(Long id, Long userId, String email, String name, String registrationNo,
                                 String address, String city, String state, String phone, String emergencyContact,
                                 Double latitude, Double longitude, String status, String rejectionReason,
                                 LocalDateTime createdAt) {
            this(id, userId, email, name, registrationNo, address, city, state, phone, emergencyContact,
                    latitude, longitude, status, rejectionReason, createdAt, null, true);
        }
    }

    public record HospitalStaffView(Long id, String name, String role, String phone, String email) {
    }

    public record HospitalDetailAdminView(
            Long id, Long userId, String email, String name, HospitalType type, String registrationNo,
            String address, String city, String state, String postalCode, String phone, String emergencyContact,
            boolean is24x7, String bloodBankPhone, Double latitude, Double longitude, String status,
            String rejectionReason, LocalDateTime verifiedAt, Long verifiedBy, LocalDateTime createdAt,
            String adminNotes, boolean enabled, List<HospitalStaffView> staff,
            long totalRequests, long activeRequests
    ) {
    }

    public record DonorAdminView(
            Long id, Long userId, String fullNameMasked, BloodGroup bloodGroup, Gender gender,
            String city, String state, Double latitude, Double longitude, String status,
            Integer reliabilityScore, Integer totalDonations, Integer totalUnitsDonated,
            LocalDate lastDonationDate, Boolean enabled, LocalDateTime createdAt,
            String maskedPhone, String maskedEmail
    ) {
    }

    public record DonorDonationHistoryView(
            Long id, String hospitalName, String bloodComponent, Integer units,
            LocalDate donationDate, String verifiedBy
    ) {
    }

    public record DonorResponseHistoryView(
            Long id, Long requestId, String hospitalName, BloodGroup bloodGroupNeeded,
            Urgency urgency, DonorResponseStatus status, LocalDateTime responseTime
    ) {
    }

    public record DonorDetailAdminView(
            Long id, Long userId, String fullName, BloodGroup bloodGroup, Gender gender,
            LocalDate dateOfBirth, Double weightKg, String city, String state,
            Double latitude, Double longitude, String status, Integer reliabilityScore,
            Integer noShowCount, Integer totalDonations, Integer totalUnitsDonated,
            LocalDate lastDonationDate, Boolean available, Boolean healthDeclarationOk,
            Boolean locationConsent, Integer alertRadiusKm, String emergencyContactName,
            String emergencyContactPhoneMasked, String phoneMasked, String emailMasked,
            Boolean enabled, LocalDateTime createdAt, String adminNotes,
            List<DonorDonationHistoryView> donationHistory,
            List<DonorResponseHistoryView> responseHistory
    ) {
    }

    public record DonorRevealView(
            Long donorId, String fullName, String phone, String email,
            String emergencyContactPhone, LocalDateTime revealedAt,
            String reason, String actorEmail
    ) {
    }

    public record RequestAdminView(
            Long id, Long hospitalId, String hospitalName, String hospitalCity,
            String patientNameMasked, BloodGroup bloodGroupNeeded, BloodComponent component,
            int unitsNeeded, int unitsAccepted, Urgency urgency, RequestStatus status,
            Integer reachWithinMinutes, LocalDateTime expiresAt, LocalDateTime createdAt
    ) {
    }

    public record RequestResponseAdminView(
            Long responseId, Long donorId, String donorMaskedName, BloodGroup donorBloodGroup,
            DonorResponseStatus status, LocalDateTime responseTime, LocalDateTime reachDeadline,
            LocalDateTime confirmedAt
    ) {
    }

    public record RequestDetailAdminView(
            Long id, Long hospitalId, String hospitalName, String hospitalCity, String hospitalPhone,
            String patientNameMasked, BloodGroup bloodGroupNeeded, BloodComponent component,
            int unitsNeeded, int unitsAccepted, Urgency urgency, RequestStatus status,
            Integer reachWithinMinutes, String notes, LocalDateTime expiresAt, LocalDateTime createdAt,
            List<RequestResponseAdminView> responses
    ) {
    }

    public record AdminProfileView(
            Long id, String email, String phone, String role,
            LocalDateTime lastLoginAt, LocalDateTime createdAt
    ) {
    }

    public record PageResponse<T>(
            List<T> content, int page, int size, long totalElements, int totalPages, boolean last
    ) {
    }

    public record RejectRequest(@NotBlank @Size(max = 500) String reason) {
    }

    public record SuspendRequest(@NotBlank @Size(max = 500) String reason) {
    }

    public record AdminNotesRequest(@Size(max = 2000) String notes) {
    }

    public record RevealContactRequest(@NotBlank @Size(max = 200) String reason) {
    }

    public record CancelRequestAdmin(@NotBlank @Size(max = 500) String reason) {
    }

    public record PasswordResetAuditView(
            Long id,
            String email,
            String ipAddress,
            String reasonCode,
            String details,
            LocalDateTime createdAt
    ) {
    }

    public record Stats(long donors, long hospitals, long pendingHospitals, long openRequests,
                        long filledRequests, long totalRequests, long activeDonors,
                        double fulfillmentRatePercent, long donations30Days) {
        public Stats(long donors, long hospitals, long pendingHospitals, long openRequests,
                     long filledRequests, long totalRequests) {
            this(donors, hospitals, pendingHospitals, openRequests, filledRequests, totalRequests,
                    donors, totalRequests > 0 ? Math.round((double) filledRequests / totalRequests * 1000.0) / 10.0 : 0.0, filledRequests);
        }
    }

    public record HospitalSelfView(String name, String city, String status, String rejectionReason,
                                   Double latitude, Double longitude) {
    }

    public record ChangePasswordRequest(
            @NotBlank String currentPassword,
            @NotBlank @Size(min = 8, max = 64) String newPassword
    ) {
    }

    public record StepUpRequest(@NotBlank String password) {
    }

    public record TotpStatusView(boolean enabled, LocalDateTime verifiedAt, long remainingRecoveryCodes) {
    }

    public record TotpSetupView(String secret, String otpauthUri, String issuer, String account) {
    }

    public record TotpConfirmRequest(@NotBlank @Size(min = 6, max = 12) String code) {
    }

    public record TotpVerifyOrDisableRequest(
            @Size(max = 12) String totpCode,
            @Size(max = 32) String recoveryCode
    ) {
    }

    public record TotpRecoveryCodesView(boolean enabled, List<String> recoveryCodes) {
    }

    public record AuditLogView(
            Long id,
            Long actorId,
            String actorEmail,
            String action,
            String entity,
            Long entityId,
            String detailsJson,
            String ipAddress,
            LocalDateTime createdAt
    ) {
    }
}