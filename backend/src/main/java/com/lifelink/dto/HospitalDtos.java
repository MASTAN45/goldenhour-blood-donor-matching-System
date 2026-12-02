package com.lifelink.dto;

import com.lifelink.entity.HospitalType;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.LocalDateTime;
import java.time.LocalTime;

public final class HospitalDtos {
    private HospitalDtos() {
    }

    public record HospitalProfileView(
        Long id,
        String name,
        HospitalType type,
        String registrationNo,
        String address,
        String city,
        String state,
        String postalCode,
        String country,
        Double latitude,
        Double longitude,
        String phone,
        String emergencyContact,
        boolean is24x7,
        String bloodBankPhone,
        boolean verified,
        String status,
        String rejectionReason,
        LocalDateTime createdAt,
        // Staff contact person
        String staffName,
        String staffRole,
        String staffPhone,
        String staffEmail,
        // Notification & settings
        boolean notifyDonorAccepted,
        boolean notifyRequestFilled,
        boolean notifyExpiringSoon,
        String defaultUrgency,
        LocalTime quietHoursStart,
        LocalTime quietHoursEnd
    ) {
        public HospitalProfileView(
            Long id, String name, HospitalType type, String registrationNo, String address, String city,
            String state, String postalCode, String country, Double latitude, Double longitude, String phone,
            String emergencyContact, boolean is24x7, String bloodBankPhone, boolean verified, String status,
            String rejectionReason, LocalDateTime createdAt, String staffName, String staffRole, String staffPhone,
            String staffEmail, boolean notifyDonorAccepted, boolean notifyRequestFilled, boolean notifyExpiringSoon,
            String defaultUrgency
        ) {
            this(id, name, type, registrationNo, address, city, state, postalCode, country, latitude, longitude,
                 phone, emergencyContact, is24x7, bloodBankPhone, verified, status, rejectionReason, createdAt,
                 staffName, staffRole, staffPhone, staffEmail, notifyDonorAccepted, notifyRequestFilled,
                 notifyExpiringSoon, defaultUrgency, null, null);
        }
    }

    public record UpdateHospitalProfileRequest(
        @Size(max = 255) String name,
        HospitalType type,
        @Size(max = 100) String registrationNo,
        @Size(max = 1000) String address,
        @Size(max = 100) String city,
        @Size(max = 100) String state,
        @Pattern(regexp = "^[1-9][0-9]{5}$|^$", message = "Invalid 6-digit postal code") String postalCode,
        Double latitude,
        Double longitude,
        @Pattern(regexp = "^[0-9+\\- ]{6,20}$|^$", message = "Invalid phone number") String phone,
        @Pattern(regexp = "^[0-9+\\- ]{6,20}$|^$", message = "Invalid emergency contact") String emergencyContact,
        Boolean is24x7,
        @Pattern(regexp = "^[0-9+\\- ]{6,20}$|^$", message = "Invalid blood bank phone") String bloodBankPhone,
        LocalTime quietHoursStart,
        LocalTime quietHoursEnd
    ) {
        public UpdateHospitalProfileRequest(
            String name, HospitalType type, String address, String city, String state, String postalCode,
            Double latitude, Double longitude, String phone, String emergencyContact, Boolean is24x7,
            String bloodBankPhone
        ) {
            this(name, type, null, address, city, state, postalCode, latitude, longitude, phone,
                 emergencyContact, is24x7, bloodBankPhone, null, null);
        }
    }

    public record HospitalStaffRequest(
        @Size(max = 255) String staffName,
        @Size(max = 100) String staffRole,
        @Pattern(regexp = "^[0-9+\\- ]{6,20}$|^$", message = "Invalid phone number") String staffPhone,
        @Email(message = "Invalid email format") @Size(max = 255) String staffEmail
    ) {}

    public record HospitalStaffView(
        String staffName,
        String staffRole,
        String staffPhone,
        String staffEmail
    ) {}

    public record HospitalStaffMemberView(
        Long id,
        String name,
        String role,
        String phone,
        String email,
        LocalDateTime createdAt
    ) {}

    public record CreateStaffMemberRequest(
        @NotBlank(message = "Name is required") @Size(max = 255) String name,
        @NotBlank(message = "Role is required") @Size(max = 100) String role,
        @NotBlank(message = "Phone number is required")
        @Pattern(regexp = "^[0-9+\\- ]{6,20}$", message = "Invalid phone number") String phone,
        @Email(message = "Invalid email format") @Size(max = 255) String email
    ) {}

    public record UpdateStaffMemberRequest(
        @Size(max = 255) String name,
        @Size(max = 100) String role,
        @Pattern(regexp = "^[0-9+\\- ]{6,20}$|^$", message = "Invalid phone number") String phone,
        @Email(message = "Invalid email format") @Size(max = 255) String email
    ) {}

    public record HospitalSettingsRequest(
        Boolean notifyDonorAccepted,
        Boolean notifyRequestFilled,
        Boolean notifyExpiringSoon,
        @Pattern(regexp = "^(CRITICAL|URGENT|ROUTINE)$", message = "Urgency must be CRITICAL, URGENT or ROUTINE") String defaultUrgency,
        LocalTime quietHoursStart,
        LocalTime quietHoursEnd
    ) {
        public HospitalSettingsRequest(
            Boolean notifyDonorAccepted,
            Boolean notifyRequestFilled,
            Boolean notifyExpiringSoon,
            String defaultUrgency
        ) {
            this(notifyDonorAccepted, notifyRequestFilled, notifyExpiringSoon, defaultUrgency, null, null);
        }
    }

    public record HospitalSettingsView(
        boolean notifyDonorAccepted,
        boolean notifyRequestFilled,
        boolean notifyExpiringSoon,
        String defaultUrgency,
        LocalTime quietHoursStart,
        LocalTime quietHoursEnd
    ) {
        public HospitalSettingsView(
            boolean notifyDonorAccepted,
            boolean notifyRequestFilled,
            boolean notifyExpiringSoon,
            String defaultUrgency
        ) {
            this(notifyDonorAccepted, notifyRequestFilled, notifyExpiringSoon, defaultUrgency, null, null);
        }
    }
}
