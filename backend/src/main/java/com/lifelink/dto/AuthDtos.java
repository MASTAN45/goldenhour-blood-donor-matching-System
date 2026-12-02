package com.lifelink.dto;

import com.lifelink.entity.BloodGroup;
import com.lifelink.entity.Gender;
import jakarta.validation.constraints.*;
import java.time.LocalDate;

public final class AuthDtos {
    private AuthDtos() {
    }

    public record RegisterDonorRequest(
            @Email @NotBlank String email,
            @NotBlank @Size(min = 8, max = 100) String password,
            @NotBlank @Pattern(regexp = "^[0-9+\\- ]{8,20}$", message = "Invalid phone number") String phone,
            @NotBlank String fullName,
            @NotNull @Past LocalDate dateOfBirth,
            @NotNull Gender gender,
            @NotNull BloodGroup bloodGroup,
            @NotNull @DecimalMin("30.0") @DecimalMax("200.0") Double weightKg,
            boolean healthDeclarationOk,
            @PastOrPresent LocalDate lastDonationDate,
            @Size(max = 32) String privacyPolicyVersion,
            Boolean privacyConsentAccepted,
            Boolean healthConsentAccepted,
            Boolean locationConsentAccepted) {
        public RegisterDonorRequest(
                String email,
                String password,
                String phone,
                String fullName,
                LocalDate dateOfBirth,
                Gender gender,
                BloodGroup bloodGroup,
                Double weightKg,
                boolean healthDeclarationOk,
                LocalDate lastDonationDate) {
            this(email, password, phone, fullName, dateOfBirth, gender, bloodGroup, weightKg,
                    healthDeclarationOk, lastDonationDate, null, null, null, null);
        }
    }

    public record RegisterHospitalRequest(
            @Email @NotBlank String email,
            @NotBlank @Size(min = 8, max = 100) String password,
            @NotBlank @Pattern(regexp = "^[0-9+\\- ]{8,20}$", message = "Invalid phone number") String phone,
            @NotBlank String name,
            com.lifelink.entity.HospitalType type,
            @NotBlank String registrationNo,
            Boolean is24x7,
            @NotBlank String address,
            @NotBlank String city,
            String state,
            @Pattern(regexp = "^\\d{6}$", message = "Pincode must be 6 digits") String postalCode,
            @NotNull Double latitude,
            @NotNull Double longitude,
            String bloodBankPhone,
            String emergencyContact) {
    }

    public record LoginRequest(
            @Email @NotBlank String email,
            @NotBlank String password,
            @jakarta.validation.constraints.Size(max = 12) String totpCode,
            @jakarta.validation.constraints.Size(max = 32) String recoveryCode) {
        public LoginRequest(String email, String password) {
            this(email, password, null, null);
        }
    }

    public record RefreshRequest(@NotBlank String refreshToken) {
    }

    public record AuthResponse(
            String accessToken,
            String refreshToken,
            Long userId,
            String email,
            String role,
            boolean totpEnabled) {
        public AuthResponse(String accessToken, String refreshToken, Long userId, String email, String role) {
            this(accessToken, refreshToken, userId, email, role, false);
        }
    }
}