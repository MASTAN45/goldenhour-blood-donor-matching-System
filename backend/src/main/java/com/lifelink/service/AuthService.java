package com.lifelink.service;

import com.lifelink.dto.AuthDtos.*;
import com.lifelink.entity.*;
import com.lifelink.repository.*;
import com.lifelink.security.JwtService;
import com.lifelink.security.LoginThrottleService;
import com.lifelink.security.RefreshTokenService;
import com.lifelink.util.TextSanitizer;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class AuthService {
    private static final String INVALID_CREDENTIALS_MSG = "Invalid email or password";

    private final UserRepository users;
    private final DonorProfileRepository donors;
    private final HospitalRepository hospitals;
    private final RefreshTokenService refreshTokenService;
    private final EmailOutboxRepository emailOutbox;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    private final GeoService geo;
    private final RegistrationRules rules;
    private final LoginThrottleService loginThrottle;

    private volatile String dummyPasswordHash;

    @Autowired(required = false)
    private Clock clock;

    private com.lifelink.security.AdminTotpService adminTotpService;

    @Autowired(required = false)
    public void setAdminTotpService(com.lifelink.security.AdminTotpService adminTotpService) {
        this.adminTotpService = adminTotpService;
    }

    @Value("${lifelink.hospital.auto-verify:true}")
    private boolean autoVerifyHospitals;

    @Transactional
    public AuthResponse registerDonor(RegisterDonorRequest r) {
        rules.checkDonor(r);
        LocalDateTime now = clock != null ? LocalDateTime.now(clock) : LocalDateTime.now();
        User u = createUser(r.email(), RegistrationRules.normalizePhone(r.phone()), r.password(), Role.DONOR);
        String policyVersion = r.privacyPolicyVersion() != null && !r.privacyPolicyVersion().isBlank()
                ? TextSanitizer.cleanAndLimit(r.privacyPolicyVersion(), 32)
                : DonorProfile.CURRENT_PRIVACY_POLICY_VERSION;
        boolean privacyAccepted = Boolean.TRUE.equals(r.privacyConsentAccepted());
        boolean healthAccepted = r.healthDeclarationOk() || Boolean.TRUE.equals(r.healthConsentAccepted());
        boolean locationAccepted = Boolean.TRUE.equals(r.locationConsentAccepted());

        donors.save(DonorProfile.builder()
                .user(u).fullName(TextSanitizer.cleanAndLimit(r.fullName(), 80)).dateOfBirth(r.dateOfBirth())
                .gender(r.gender()).bloodGroup(r.bloodGroup()).weightKg(r.weightKg())
                .healthDeclarationOk(r.healthDeclarationOk())
                .lastDonationDate(r.lastDonationDate())
                .locationConsent(locationAccepted)
                .privacyPolicyVersion(privacyAccepted ? policyVersion : null)
                .privacyConsentAt(privacyAccepted ? now : null)
                .healthConsentAt(healthAccepted ? now : null)
                .locationConsentAt(locationAccepted ? now : null)
                .build());
        try {
            emailOutbox.save(EmailOutbox.builder()
                    .user(u)
                    .emailType(EmailType.DONOR_WELCOME)
                    .build());
        } catch (Exception ignored) {
        }
        return issue(u);
    }

    @Transactional
    public AuthResponse registerHospital(RegisterHospitalRequest r) {
        rules.checkHospital(r);
        if (!geo.isValidIndiaCoordinate(r.latitude(), r.longitude())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Coordinates must be within India (lat 5-40, lon 65-100)");
        }
        if (hospitals.existsByRegistrationNo(r.registrationNo())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Registration number already exists");
        }
        User u = createUser(r.email(), RegistrationRules.normalizePhone(r.phone()), r.password(), Role.REQUESTER);
        hospitals.save(Hospital.builder()
                .user(u)
                .name(TextSanitizer.cleanAndLimit(r.name(), 120))
                .type(r.type())
                .registrationNo(TextSanitizer.cleanAndLimit(r.registrationNo(), 50))
                .is24x7(r.is24x7() != null && r.is24x7())
                .address(TextSanitizer.cleanAndLimit(r.address(), 500))
                .city(TextSanitizer.cleanAndLimit(r.city(), 100))
                .state(TextSanitizer.cleanAndLimit(r.state(), 100))
                .postalCode(TextSanitizer.cleanAndLimit(r.postalCode(), 20))
                .latitude(r.latitude()).longitude(r.longitude())
                .phone(RegistrationRules.normalizePhone(r.phone()))
                .bloodBankPhone(TextSanitizer.cleanAndLimit(r.bloodBankPhone(), 20))
                .emergencyContact(TextSanitizer.cleanAndLimit(r.emergencyContact(), 100))
                .verified(autoVerifyHospitals).build());
        try {
            emailOutbox.save(EmailOutbox.builder()
                    .user(u)
                    .emailType(EmailType.HOSPITAL_WELCOME)
                    .build());
        } catch (Exception ignored) {
        }
        return issue(u);
    }

    @Transactional
    public AuthResponse login(LoginRequest r) {
        return login(r, null);
    }

    @Transactional
    public AuthResponse login(LoginRequest r, String clientIp) {
        String normalizedEmail = r.email() == null ? "" : r.email().trim().toLowerCase(Locale.ROOT);
        loginThrottle.checkAllowed(normalizedEmail, clientIp);

        User u = users.findByEmail(normalizedEmail).orElse(null);
        // Constant-time BCrypt work even for unknown emails
        String hashToVerify = u != null ? u.getPasswordHash() : getDummyPasswordHash();
        boolean passwordOk = encoder.matches(r.password(), hashToVerify);

        if (u == null || !u.isEnabled() || !passwordOk) {
            boolean isAdminTarget = u != null && u.getRole() == Role.ADMIN;
            loginThrottle.recordFailure(normalizedEmail, clientIp, isAdminTarget);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, INVALID_CREDENTIALS_MSG);
        }

        if (u.getRole() == Role.ADMIN && u.isTotpEnabled() && adminTotpService != null) {
            boolean hasOtp = r.totpCode() != null && !r.totpCode().isBlank();
            boolean hasRecovery = r.recoveryCode() != null && !r.recoveryCode().isBlank();
            if (!hasOtp && !hasRecovery) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                        "TOTP_REQUIRED: Enter the 6-digit authenticator code or a recovery code.");
            }
            if (!adminTotpService.consumeLoginSecondFactor(u, r.totpCode(), r.recoveryCode())) {
                loginThrottle.recordFailure(normalizedEmail, clientIp, true);
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                        "Invalid two-factor authentication code");
            }
        }

        loginThrottle.recordSuccess(normalizedEmail, clientIp);
        u.setLastLoginAt(LocalDateTime.now());
        users.save(u);
        return issue(u);
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse refresh(String token) {
        RefreshTokenService.RotationResult rotated = refreshTokenService.rotate(token);
        User u = rotated.user();
        return new AuthResponse(jwt.generateAccessToken(u), rotated.rawToken(),
                u.getId(), u.getEmail(), u.getRole().name(), u.isTotpEnabled());
    }

    @Transactional
    public void logout(String token) {
        refreshTokenService.revokeByRawToken(token);
    }

    private User createUser(String email, String phone, String rawPassword, Role role) {
        String e = email.trim().toLowerCase(Locale.ROOT);
        if (users.existsByEmail(e)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Email already registered");
        }
        return users.save(User.builder().email(e).phone(phone)
                .passwordHash(encoder.encode(rawPassword)).role(role).build());
    }

    private AuthResponse issue(User u) {
        String rawRefreshToken = refreshTokenService.issue(u);
        return new AuthResponse(jwt.generateAccessToken(u), rawRefreshToken,
                u.getId(), u.getEmail(), u.getRole().name(), u.isTotpEnabled());
    }

    private String getDummyPasswordHash() {
        String cached = dummyPasswordHash;
        if (cached == null) {
            cached = encoder.encode("GoldenHourDummyTimingGuard!2026#");
            dummyPasswordHash = cached;
        }
        return cached;
    }
}
