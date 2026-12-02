package com.lifelink.service;

import com.lifelink.dto.AuthDtos.RegisterDonorRequest;
import com.lifelink.dto.AuthDtos.RegisterHospitalRequest;
import com.lifelink.exception.FieldErrorsException;
import com.lifelink.repository.HospitalRepository;
import com.lifelink.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import java.time.LocalDate;
import java.time.Period;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/** Server-side registration rules. The UI mirrors them for instant feedback, but this is the real gate. */
@Service
@RequiredArgsConstructor
public class RegistrationRules {
    private static final Pattern MOBILE = Pattern.compile("^[6-9][0-9]{9}$");
    private static final Pattern GMAIL_LOCAL = Pattern.compile("^[a-z0-9][a-z0-9.]{4,28}[a-z0-9]$");
    private static final Pattern EMAIL = Pattern.compile("^[A-Za-z0-9._%+\\-]{1,64}@[A-Za-z0-9.\\-]{1,190}\\.[A-Za-z]{2,24}$");
    private static final Pattern PERSON_NAME = Pattern.compile("^\\p{L}[\\p{L} .'\\-]{1,59}$");
    private static final Pattern REG_NO = Pattern.compile("^[A-Za-z0-9][A-Za-z0-9/\\-]{4,29}$");
    private static final Set<String> COMMON = Set.of("password", "password1", "password@123", "password@1234",
            "admin@123", "qwerty123", "welcome123", "welcome@123", "letmein123", "iloveyou1", "12345678",
            "123456789", "abcd1234", "abc@1234");

    private final UserRepository users;
    private final HospitalRepository hospitals;

    @Value("${lifelink.donor.allowed-email-domains:gmail.com}")
    private String allowedDonorDomains;

    /** +91 / 91 / leading 0 are stripped, spaces and dashes removed. */
    public static String normalizePhone(String raw) {
        if (raw == null) return "";
        String d = raw.replaceAll("[\\s\\-()]", "");
        if (d.startsWith("+91")) d = d.substring(3);
        else if (d.startsWith("91") && d.length() == 12) d = d.substring(2);
        else if (d.startsWith("0") && d.length() == 11) d = d.substring(1);
        return d;
    }

    public boolean phoneTaken(String raw) {
        return users.existsByPhone(normalizePhone(raw));
    }

    public boolean emailTaken(String raw) {
        String e = raw.trim().toLowerCase();
        if (users.existsByEmail(e)) return true;
        int at = e.indexOf('@');
        if (at > 0 && e.endsWith("@gmail.com")) {
            String canon = e.substring(0, at).split("\\+")[0].replace(".", "");
            return users.countCanonicalGmail(canon) > 0;
        }
        return false;
    }

    public boolean hospitalNameTaken(String name, String city) {
        return hospitals.existsByNameIgnoreCaseAndCityIgnoreCase(name.trim(), city.trim());
    }

    public void checkDonor(RegisterDonorRequest r) {
        Map<String, String> bad = new LinkedHashMap<>();
        String email = r.email().trim().toLowerCase();
        emailRules(email, true, bad);
        phoneRules(r.phone(), bad);
        passwordRules(r.password(), email, bad);
        if (r.fullName() == null || !PERSON_NAME.matcher(r.fullName().trim()).matches()) {
            bad.put("fullName", "Enter your full name (letters, spaces, . ' - only)");
        }
        if (r.dateOfBirth() != null) {
            int age = Period.between(r.dateOfBirth(), LocalDate.now()).getYears();
            if (age < 18) bad.put("dateOfBirth", "You must be at least 18 years old to donate blood");
            else if (age > 65) bad.put("dateOfBirth", "Donors are accepted up to 65 years of age");
        }
        if (Boolean.FALSE.equals(r.privacyConsentAccepted())) {
            bad.put("privacyConsentAccepted", "Privacy policy consent is required");
        }
        if (Boolean.FALSE.equals(r.healthConsentAccepted())) {
            bad.put("healthConsentAccepted", "Health data consent is required");
        }
        failIfAny(bad);
        Map<String, String> dup = new LinkedHashMap<>();
        if (emailTaken(email)) dup.put("email", "This email is already registered. Try signing in instead.");
        if (phoneTaken(r.phone())) dup.put("phone", "This mobile number is already registered.");
        conflictIfAny(dup);
    }

    public void checkHospital(RegisterHospitalRequest r) {
        Map<String, String> bad = new LinkedHashMap<>();
        String email = r.email().trim().toLowerCase();
        emailRules(email, false, bad);
        phoneRules(r.phone(), bad);
        passwordRules(r.password(), email, bad);
        if (r.name() == null || r.name().trim().length() < 3 || r.name().trim().length() > 120) {
            bad.put("name", "Hospital name must be 3 to 120 characters");
        }
        if (r.registrationNo() == null || !REG_NO.matcher(r.registrationNo().trim()).matches()) {
            bad.put("registrationNo", "Registration number must be 5 to 30 letters, numbers, / or -");
        }
        if (r.address() == null || r.address().trim().length() < 10) {
            bad.put("address", "Enter the full address (at least 10 characters)");
        }
        if (r.city() == null || r.city().trim().length() < 2) {
            bad.put("city", "Enter the city");
        }
        failIfAny(bad);
        Map<String, String> dup = new LinkedHashMap<>();
        if (emailTaken(email)) dup.put("email", "This email is already registered.");
        if (phoneTaken(r.phone())) dup.put("phone", "This mobile number is already registered.");
        if (hospitals.existsByRegistrationNo(r.registrationNo().trim())) {
            dup.put("registrationNo", "This registration number is already registered.");
        }
        if (hospitalNameTaken(r.name(), r.city())) {
            dup.put("name", "A hospital with this name already exists in this city.");
        }
        conflictIfAny(dup);
    }

    private void emailRules(String email, boolean donor, Map<String, String> errors) {
        if (email.isEmpty() || email.contains("..") || !EMAIL.matcher(email).matches()) {
            errors.put("email", donor ? "Enter a valid Gmail address, for example name@gmail.com" : "Enter a valid email address");
            return;
        }
        String domain = email.substring(email.indexOf('@') + 1);
        if (donor) {
            Set<String> allowed = new HashSet<>(Arrays.asList(allowedDonorDomains.toLowerCase().replace(" ", "").split(",")));
            if (!allowed.contains(domain)) {
                errors.put("email", "Please use a Gmail address (name@gmail.com)");
                return;
            }
        }
        if (domain.equals("gmail.com") && !GMAIL_LOCAL.matcher(email.substring(0, email.indexOf('@'))).matches()) {
            errors.put("email", "Gmail names use 6 to 30 letters, numbers or dots, and cannot start or end with a dot");
        }
    }

    private void phoneRules(String raw, Map<String, String> errors) {
        if (!MOBILE.matcher(normalizePhone(raw)).matches()) {
            errors.put("phone", "Enter a valid 10-digit Indian mobile number starting with 6, 7, 8 or 9");
        }
    }

    public static String validatePasswordIssues(String pw, String email) {
        List<String> need = new ArrayList<>();
        if (pw == null || pw.length() < 8) need.add("at least 8 characters");
        else if (pw.length() > 64) need.add("at most 64 characters");
        if (pw != null) {
            if (!pw.matches("(?s).*[A-Z].*")) need.add("an uppercase letter");
            if (!pw.matches("(?s).*[a-z].*")) need.add("a lowercase letter");
            if (!pw.matches("(?s).*[0-9].*")) need.add("a number");
            if (!pw.matches("(?s).*[^A-Za-z0-9].*")) need.add("a special character");
            if (pw.chars().anyMatch(Character::isWhitespace)) need.add("no spaces");
            if (COMMON.contains(pw.toLowerCase())) need.add("a less common password");
            String safeEmail = email == null ? "" : email.toLowerCase();
            String local = safeEmail.contains("@") ? safeEmail.substring(0, safeEmail.indexOf('@')) : "";
            if (local.length() >= 4 && pw.toLowerCase().contains(local)) need.add("no part of your email");
        }
        return need.isEmpty() ? null : "Password needs " + String.join(", ", need);
    }

    private void passwordRules(String pw, String email, Map<String, String> errors) {
        String issue = validatePasswordIssues(pw, email);
        if (issue != null) errors.put("password", issue);
    }

    private void failIfAny(Map<String, String> bad) {
        if (!bad.isEmpty()) {
            throw new FieldErrorsException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED",
                    "Please correct the highlighted fields", bad);
        }
    }

    private void conflictIfAny(Map<String, String> dup) {
        if (!dup.isEmpty()) {
            throw new FieldErrorsException(HttpStatus.CONFLICT, "DUPLICATE_ACCOUNT",
                    "An account with these details already exists", dup);
        }
    }
}