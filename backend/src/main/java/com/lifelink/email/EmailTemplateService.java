package com.lifelink.email;

import com.lifelink.entity.BloodGroup;
import com.lifelink.entity.Urgency;
import com.lifelink.service.BloodLabel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Service("legacyEmailTemplateService")
public class EmailTemplateService {
    
    @Value("${app.base-url}")
    private String appBaseUrl;
    
    @Value("${email.from.name}")
    private String fromName;
    
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd MMM yyyy");
    
    // HTML escape all dynamic values (basic implementation)
    private String esc(String value) {
        if (value == null) return "";
        return value
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#x27;");
    }
    
    public EmailContent emailVerification(String firstName, String token) {
        String verifyUrl = appBaseUrl + "/verify-email#token=" + token;
        
        String html = template(
            "Verify your email address",
            String.format("""
                <p>Hi %s,</p>
                <p>Please verify your email address to receive blood request alerts near you.</p>
                <p style="margin: 30px 0;">
                    <a href="%s" class="button">Verify Email Address</a>
                </p>
                <p style="font-size: 14px; color: #666;">
                    This link expires in 24 hours. If you didn't create a GoldenHour account, you can safely ignore this email.
                </p>
                """, esc(firstName), verifyUrl)
        );
        
        String text = String.format("""
            Hi %s,
            
            Please verify your email address to receive blood request alerts near you.
            
            Verify your email: %s
            
            This link expires in 24 hours.
            
            -- GoldenHour Team
            """, firstName, verifyUrl);
        
        return new EmailContent("Verify your email address", html, text);
    }
    
    public EmailContent passwordReset(String firstName, String token) {
        String resetUrl = appBaseUrl + "/reset-password#token=" + token;
        
        String html = template(
            "Reset your password",
            String.format("""
                <p>Hi %s,</p>
                <p>You requested to reset your password. Click the button below to set a new password.</p>
                <p style="margin: 30px 0;">
                    <a href="%s" class="button">Reset Password</a>
                </p>
                <p style="font-size: 14px; color: #666;">
                    This link expires in 24 hours. If you didn't request this, please ignore this email. Your password won't change.
                </p>
                """, esc(firstName), resetUrl)
        );
        
        String text = String.format("""
            Hi %s,
            
            You requested to reset your password.
            
            Reset your password: %s
            
            This link expires in 24 hours.
            
            -- GoldenHour Team
            """, firstName, resetUrl);
        
        return new EmailContent("Reset your password", html, text);
    }
    
    public EmailContent hospitalApproved(String hospitalName) {
        String html = template(
            "Your hospital has been approved",
            String.format("""
                <p>Hi %s team,</p>
                <p>Your hospital registration has been approved. You can now post blood requirements.</p>
                <p style="margin: 30px 0;">
                    <a href="%s/hospital" class="button">Go to Dashboard</a>
                </p>
                """, esc(hospitalName), appBaseUrl)
        );
        
        String text = String.format("""
            Hi %s team,
            
            Your hospital registration has been approved. You can now post blood requirements.
            
            Dashboard: %s/hospital
            
            -- GoldenHour Team
            """, hospitalName, appBaseUrl);
        
        return new EmailContent("Your hospital has been approved", html, text);
    }
    
    public EmailContent hospitalRejected(String hospitalName, String reason) {
        String html = template(
            "Hospital registration update",
            String.format("""
                <p>Hi %s team,</p>
                <p>We were unable to approve your hospital registration at this time.</p>
                <p style="background: #fff3cd; border-left: 4px solid #ffc107; padding: 15px; margin: 20px 0;">
                    <strong>Reason:</strong> %s
                </p>
                <p>Please contact us if you have questions or would like to resubmit your application.</p>
                """, esc(hospitalName), esc(reason))
        );
        
        String text = String.format("""
            Hi %s team,
            
            We were unable to approve your hospital registration at this time.
            
            Reason: %s
            
            Please contact us if you have questions.
            
            -- GoldenHour Team
            """, hospitalName, reason);
        
        return new EmailContent("Hospital registration update", html, text);
    }
    
    public EmailContent donationThankYou(String firstName, LocalDate nextEligibleDate) {
        String html = template(
            "Thank you for donating",
            String.format("""
                <p>Hi %s,</p>
                <p>Thank you for donating blood. Your generosity helps save lives.</p>
                <p style="background: #d1ecf1; border-left: 4px solid #17a2b8; padding: 15px; margin: 20px 0;">
                    <strong>Next eligible date:</strong> %s
                </p>
                <p>You'll receive a reminder when you can donate again.</p>
                """, esc(firstName), nextEligibleDate.format(DATE_FORMAT))
        );
        
        String text = String.format("""
            Hi %s,
            
            Thank you for donating blood. Your generosity helps save lives.
            
            Next eligible date: %s
            
            You'll receive a reminder when you can donate again.
            
            -- GoldenHour Team
            """, firstName, nextEligibleDate.format(DATE_FORMAT));
        
        return new EmailContent("Thank you for donating", html, text);
    }
    
    public EmailContent cooldownReminder(String firstName, BloodGroup bloodGroup) {
        String html = template(
            "You can donate again",
            String.format("""
                <p>Hi %s,</p>
                <p>Your donation cooldown period has ended. You can now donate %s blood again.</p>
                <p style="margin: 30px 0;">
                    <a href="%s/donor/nearby" class="button">View Nearby Requests</a>
                </p>
                """, esc(firstName), esc(BloodLabel.of(bloodGroup)), appBaseUrl)
        );
        
        String text = String.format("""
            Hi %s,
            
            Your donation cooldown period has ended. You can now donate %s blood again.
            
            View requests: %s/donor/nearby
            
            -- GoldenHour Team
            """, firstName, BloodLabel.of(bloodGroup), appBaseUrl);
        
        return new EmailContent("You can donate again", html, text);
    }
    
    public EmailContent requestAlert(
            String firstName,
            BloodGroup bloodGroup,
            int unitsNeeded,
            Urgency urgency,
            String hospitalName,
            String hospitalCity,
            double distanceKm,
            Integer reachWithinMinutes,
            Long requestId,
            String unsubscribeToken) {
        
        String subject = switch (urgency) {
            case CRITICAL -> String.format("Urgent: %s blood needed at %s, %.1f km from you",
                BloodLabel.of(bloodGroup), hospitalName, distanceKm);
            case URGENT -> String.format("%s blood needed at %s",
                BloodLabel.of(bloodGroup), hospitalName);
            case ROUTINE -> String.format("Planned transfusion: %s donors needed",
                BloodLabel.of(bloodGroup));
        };
        
        String urgencyColor = urgency == Urgency.CRITICAL ? "#dc2626" : 
                             urgency == Urgency.URGENT ? "#f59e0b" : "#3b82f6";
        
        String reachWindowText = reachWithinMinutes != null ?
            String.format("<p><strong>Time window:</strong> Please reach within %d minutes if you accept.</p>", reachWithinMinutes) :
            "";
        
        String viewUrl = appBaseUrl + "/donor/nearby?request=" + requestId;
        String unsubUrl = appBaseUrl + "/unsubscribe?token=" + unsubscribeToken;
        
        String html = template(
            subject,
            String.format("""
                <p>Hi %s,</p>
                <div style="background: %s; color: white; padding: 15px; margin: 20px 0; border-radius: 8px;">
                    <strong style="font-size: 16px;">%s</strong>
                </div>
                <table style="width: 100%%; border-collapse: collapse; margin: 20px 0;">
                    <tr><td style="padding: 8px; border-bottom: 1px solid #eee;"><strong>Blood Group:</strong></td><td style="padding: 8px; border-bottom: 1px solid #eee;">%s</td></tr>
                    <tr><td style="padding: 8px; border-bottom: 1px solid #eee;"><strong>Units Needed:</strong></td><td style="padding: 8px; border-bottom: 1px solid #eee;">%d</td></tr>
                    <tr><td style="padding: 8px; border-bottom: 1px solid #eee;"><strong>Hospital:</strong></td><td style="padding: 8px; border-bottom: 1px solid #eee;">%s, %s</td></tr>
                    <tr><td style="padding: 8px; border-bottom: 1px solid #eee;"><strong>Distance:</strong></td><td style="padding: 8px; border-bottom: 1px solid #eee;">%.1f km</td></tr>
                </table>
                %s
                <p style="margin: 30px 0;">
                    <a href="%s" class="button">View Request</a>
                </p>
                <p style="font-size: 13px; color: #666; margin-top: 30px;">
                    You can donate if 90 days (men) or 120 days (women) have passed since your last donation.
                </p>
                <p style="font-size: 12px; color: #999; margin-top: 20px;">
                    <a href="%s" style="color: #999;">Unsubscribe from alerts</a> | 
                    <a href="%s/donor/settings" style="color: #999;">Notification preferences</a>
                </p>
                """,
                esc(firstName), urgencyColor, urgency.name(),
                esc(BloodLabel.of(bloodGroup)), unitsNeeded,
                esc(hospitalName), esc(hospitalCity), distanceKm,
                reachWindowText, viewUrl, unsubUrl, appBaseUrl),
            unsubUrl
        );
        
        String text = String.format("""
            Hi %s,
            
            %s
            
            Blood Group: %s
            Units Needed: %d
            Hospital: %s, %s
            Distance: %.1f km
            %s
            
            View request: %s
            
            You can donate if 90 days (men) or 120 days (women) have passed since your last donation.
            
            Unsubscribe: %s
            
            -- GoldenHour Team
            """,
            firstName, urgency.name(),
            BloodLabel.of(bloodGroup), unitsNeeded,
            hospitalName, hospitalCity, distanceKm,
            reachWithinMinutes != null ? "Time window: " + reachWithinMinutes + " minutes" : "",
            viewUrl, unsubUrl);
        
        return new EmailContent(subject, html, text);
    }
    
    private String template(String title, String content) {
        return template(title, content, null);
    }
    
    private String template(String title, String content, String unsubscribeUrl) {
        String unsubHeader = unsubscribeUrl != null ? 
            String.format("<List-Unsubscribe><%s></List-Unsubscribe>", unsubscribeUrl) : "";
        
        return String.format("""
            <!DOCTYPE html>
            <html>
            <head>
                <meta charset="utf-8">
                <meta name="viewport" content="width=device-width, initial-scale=1.0">
                <title>%s</title>
                <style>
                    body { font-family: -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif; line-height: 1.6; color: #333; margin: 0; padding: 0; }
                    .container { max-width: 600px; margin: 0 auto; padding: 20px; }
                    .header { background: #dc2626; color: white; padding: 20px; text-align: center; }
                    .content { background: white; padding: 30px; }
                    .button { display: inline-block; padding: 12px 24px; background: #dc2626; color: white !important; text-decoration: none; border-radius: 6px; font-weight: 600; }
                    .footer { text-align: center; padding: 20px; font-size: 12px; color: #666; }
                    @media (prefers-color-scheme: dark) {
                        body { background: #1a1a1a; color: #e5e5e5; }
                        .content { background: #2d2d2d; color: #e5e5e5; }
                    }
                </style>
            </head>
            <body>
                %s
                <div class="container">
                    <div class="header"><h1 style="margin: 0; font-size: 24px;">%s</h1></div>
                    <div class="content">%s</div>
                    <div class="footer">
                        <p>© 2026 GoldenHour. Urgent blood donor coordination for India.</p>
                        <p style="margin-top: 10px; font-size: 11px;">This is a transactional email. We never share your information.</p>
                    </div>
                </div>
            </body>
            </html>
            """, esc(title), unsubHeader, esc(fromName), content);
    }
    
    public record EmailContent(String subject, String html, String text) {}
}
