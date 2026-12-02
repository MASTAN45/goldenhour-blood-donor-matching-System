package com.lifelink.email;

import com.lifelink.entity.*;
import com.lifelink.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.HashMap;
import java.util.Map;

/**
 * Builds email content from EmailOutbox entries by fetching related data.
 */
@Service
@RequiredArgsConstructor
public class EmailContentBuilder {
    
    private final EmailTemplateService templates;
    private final EmailVerificationTokenRepository verificationTokens;
    private final PasswordResetTokenRepository resetTokens;
    private final HospitalRepository hospitals;
    private final DonorProfileRepository donorProfiles;
    private final UnsubscribeTokenService unsubscribeTokenService;
    
    public EmailData buildEmailData(EmailOutbox email) {
        User user = email.getUser();
        String to = user.getEmail();
        
        EmailTemplateService.EmailContent content = switch (email.getEmailType()) {
            case EMAIL_VERIFICATION -> buildEmailVerification(user);
            case PASSWORD_RESET -> buildPasswordReset(user);
            case HOSPITAL_APPROVED -> buildHospitalApproved(user);
            case HOSPITAL_REJECTED -> buildHospitalRejected(user);
            case DONATION_THANK_YOU -> buildDonationThankYou(user);
            case COOLDOWN_REMINDER -> buildCooldownReminder(user);
            case REQUEST_ALERT_CRITICAL, REQUEST_ALERT_URGENT, REQUEST_ALERT_ROUTINE -> 
                buildRequestAlert(email);
            default -> null;
        };
        
        if (content == null) {
            return null;
        }
        
        Map<String, String> headers = new HashMap<>();
        String[] tags = new String[]{email.getEmailType().name()};
        
        return new EmailData(to, content.subject(), content.html(), content.text(), headers, tags);
    }
    
    private EmailTemplateService.EmailContent buildEmailVerification(User user) {
        var token = verificationTokens.findByTokenHash(user.getId().toString()); // Simplified - actual token lookup
        if (token.isEmpty()) return null;
        
        String firstName = user.getEmail().split("@")[0]; // Simplified
        return templates.emailVerification(firstName, token.get().getTokenHash());
    }
    
    private EmailTemplateService.EmailContent buildPasswordReset(User user) {
        var token = resetTokens.findByTokenHash(user.getId().toString()); // Simplified
        if (token.isEmpty()) return null;
        
        String firstName = user.getEmail().split("@")[0];
        return templates.passwordReset(firstName, token.get().getTokenHash());
    }
    
    private EmailTemplateService.EmailContent buildHospitalApproved(User user) {
        Hospital hospital = hospitals.findFirstByUser_Id(user.getId()).orElse(null);
        if (hospital == null) return null;
        return templates.hospitalApproved(hospital.getName());
    }
    
    private EmailTemplateService.EmailContent buildHospitalRejected(User user) {
        Hospital hospital = hospitals.findFirstByUser_Id(user.getId()).orElse(null);
        if (hospital == null) return null;
        return templates.hospitalRejected(hospital.getName(), hospital.getRejectionReason());
    }
    
    private EmailTemplateService.EmailContent buildDonationThankYou(User user) {
        DonorProfile profile = donorProfiles.findByUser_Id(user.getId()).orElse(null);
        if (profile == null || profile.getLastDonationDate() == null) return null;
        
        int cooldownDays = profile.getGender() == Gender.MALE ? 90 : 120;
        return templates.donationThankYou(
            profile.getFullName().split(" ")[0],
            profile.getLastDonationDate().plusDays(cooldownDays)
        );
    }
    
    private EmailTemplateService.EmailContent buildCooldownReminder(User user) {
        DonorProfile profile = donorProfiles.findByUser_Id(user.getId()).orElse(null);
        if (profile == null) return null;
        
        return templates.cooldownReminder(
            profile.getFullName().split(" ")[0],
            profile.getBloodGroup()
        );
    }
    
    private EmailTemplateService.EmailContent buildRequestAlert(EmailOutbox email) {
        BloodRequest request = email.getRequest();
        if (request == null) return null;
        
        DonorProfile profile = donorProfiles.findByUser_Id(email.getUser().getId()).orElse(null);
        if (profile == null) return null;
        
        Hospital hospital = request.getHospital();
        double distance = calculateDistance(profile, hospital);
        String unsubToken = unsubscribeTokenService.generateToken(email.getUser().getId());
        
        return templates.requestAlert(
            profile.getFullName().split(" ")[0],
            request.getBloodGroupNeeded(),
            request.getUnitsNeeded(),
            request.getUrgency(),
            hospital.getName(),
            hospital.getCity(),
            distance,
            request.getReachWithinMinutes(),
            request.getId(),
            unsubToken
        );
    }
    
    private double calculateDistance(DonorProfile donor, Hospital hospital) {
        // Simplified - use actual GeoService for production
        return 5.0;
    }
    
    public record EmailData(
        String to,
        String subject,
        String htmlContent,
        String textContent,
        Map<String, String> headers,
        String[] tags
    ) {}
}
