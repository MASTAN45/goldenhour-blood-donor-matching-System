package com.lifelink.email;

import com.lifelink.entity.BloodRequest;
import com.lifelink.entity.EmailOutbox;
import com.lifelink.entity.User;

/**
 * Plain HTML email templates.
 * Privacy rules:
 *   - No patient name, no patient phone, no diagnosis in email body.
 *   - Hospital name and city are public information (from the profile).
 *   - Blood group and units are shown (not patient-identifying).
 *   - An unsubscribe link placeholder is included.
 */
public final class EmailTemplates {

    private EmailTemplates() {}

    public static String requestAlertSubject(BloodRequest r) {
        String bg = bloodGroupLabel(r.getBloodGroupNeeded());
        return switch (r.getUrgency()) {
            case CRITICAL -> "[Urgent] " + bg + " blood needed at " + r.getHospital().getName();
            case URGENT   -> bg + " blood request — " + r.getHospital().getCity();
            case ROUTINE  -> bg + " blood request — " + r.getHospital().getName();
        };
    }

    public static String requestAlertBody(BloodRequest r, String appBaseUrl, String unsubscribeUrl) {
        String bg = bloodGroupLabel(r.getBloodGroupNeeded());
        String urgencyLabel = switch (r.getUrgency()) {
            case CRITICAL -> "Critical — immediate need";
            case URGENT   -> "Urgent — needed today";
            case ROUTINE  -> "Routine — planned procedure";
        };
        String reachNote = switch (r.getUrgency()) {
            case CRITICAL -> "If you accept, please reach the hospital within 60 minutes.";
            case URGENT   -> "If you accept, please reach the hospital within 3 hours.";
            case ROUTINE  -> "Please arrive at your earliest convenience after accepting.";
        };

        return """
            <!DOCTYPE html>
            <html lang="en">
            <head><meta charset="UTF-8"><title>Blood Donation Request</title></head>
            <body style="font-family:sans-serif;max-width:600px;margin:0 auto;padding:20px;color:#1a1a1a;">
              <h2 style="color:#FF2D55;">GoldenHour — Blood Request Alert</h2>
              <p>A hospital near you needs blood. Your blood group may be compatible.</p>
              <table style="width:100%;border-collapse:collapse;margin:16px 0;">
                <tr><td style="padding:8px;color:#666;">Blood group needed</td>
                    <td style="padding:8px;font-weight:bold;">%s</td></tr>
                <tr><td style="padding:8px;color:#666;">Hospital</td>
                    <td style="padding:8px;">%s, %s</td></tr>
                <tr><td style="padding:8px;color:#666;">Donors needed</td>
                    <td style="padding:8px;">%d</td></tr>
                <tr><td style="padding:8px;color:#666;">Urgency</td>
                    <td style="padding:8px;">%s</td></tr>
              </table>
              <p style="color:#555;">%s</p>
              <a href="%s/donor/nearby" style="display:inline-block;background:#FF2D55;color:#fff;padding:12px 24px;border-radius:8px;text-decoration:none;font-weight:bold;margin:16px 0;">
                View request on GoldenHour
              </a>
              <hr style="margin:24px 0;border:none;border-top:1px solid #eee;">
              <p style="font-size:12px;color:#888;">
                You received this because you are registered as a blood donor on GoldenHour and have email alerts enabled.
                <a href="%s">Unsubscribe</a>
              </p>
            </body>
            </html>
            """.formatted(
                bg,
                r.getHospital().getName(), r.getHospital().getCity(),
                r.getUnitsNeeded(),
                urgencyLabel,
                reachNote,
                appBaseUrl,
                unsubscribeUrl
            );
    }

    public static String welcomeSubject() {
        return "Welcome to GoldenHour — please verify your email";
    }

    /** Welcome body without verification link (fallback). */
    public static String welcomeBody(String donorName, String appBaseUrl) {
        return welcomeBody(donorName, appBaseUrl, null);
    }

    /** Welcome body with optional email verification link. */
    public static String welcomeBody(String donorName, String appBaseUrl, String verifyUrl) {
        String verifySection = verifyUrl != null
            ? """
              <p style="margin:16px 0;">
                <strong>Please verify your email address</strong> so we can send you blood request alerts.
              </p>
              <a href="%s" style="display:inline-block;background:#D4AF37;color:#0a0a0a;padding:12px 24px;border-radius:8px;text-decoration:none;font-weight:bold;margin:8px 0;">
                Verify my email
              </a>
              <p style="font-size:12px;color:#888;margin-top:8px;">This link expires in 24 hours.</p>
              """.formatted(verifyUrl)
            : "<p>You can verify your email from your profile settings at any time.</p>";

        return """
            <!DOCTYPE html>
            <html lang="en">
            <head><meta charset="UTF-8"><title>Welcome to GoldenHour</title></head>
            <body style="font-family:sans-serif;max-width:600px;margin:0 auto;padding:20px;color:#1a1a1a;">
              <h2 style="color:#FF2D55;">Welcome to GoldenHour, %s</h2>
              <p>Your donor registration is complete.</p>
              %s
              <p style="margin-top:16px;">When a hospital posts a blood request that matches your blood group and you have verified your email, you will receive an alert here and on the app. The hospital staff will explain the donation process and check your health on the day. The medical officer makes the final decision.</p>
              <p>You can check your eligibility status, manage alert preferences, and update your profile at any time from your dashboard.</p>
              <a href="%s/donor" style="display:inline-block;background:#FF2D55;color:#fff;padding:12px 24px;border-radius:8px;text-decoration:none;font-weight:bold;margin:16px 0;">
                Go to dashboard
              </a>
              <hr style="margin:24px 0;border:none;border-top:1px solid #eee;">
              <p style="font-size:12px;color:#888;">GoldenHour — urgent blood donor coordination platform</p>
            </body>
            </html>
            """.formatted(donorName, verifySection, appBaseUrl);
    }

    public static String donationThankYouBody(String donorName, java.time.LocalDate donatedOn,
                                               java.time.LocalDate nextEligibleDate, String appBaseUrl,
                                               String unsubscribeUrl) {
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head><meta charset="UTF-8"><title>Thank you for donating</title></head>
            <body style="font-family:sans-serif;max-width:600px;margin:0 auto;padding:20px;color:#1a1a1a;">
              <h2 style="color:#FF2D55;">Thank you for donating blood</h2>
              <p>%s, your donation on %s has been confirmed. A hospital has recorded it in GoldenHour.</p>
              <p>Your next eligible donation date is <strong>%s</strong>. You will receive a reminder when your cooldown ends.</p>
              <p>You can view your full donation history from your dashboard.</p>
              <a href="%s/donor" style="display:inline-block;background:#FF2D55;color:#fff;padding:12px 24px;border-radius:8px;text-decoration:none;font-weight:bold;margin:16px 0;">
                View dashboard
              </a>
              <hr style="margin:24px 0;border:none;border-top:1px solid #eee;">
              <p style="font-size:12px;color:#888;">GoldenHour — urgent blood donor coordination platform.
                <a href="%s">Unsubscribe</a>
              </p>
            </body>
            </html>
            """.formatted(donorName, donatedOn, nextEligibleDate, appBaseUrl, unsubscribeUrl);
    }

    public static String cooldownEndedBody(String donorName, String appBaseUrl, String unsubscribeUrl) {
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head><meta charset="UTF-8"><title>Eligible to donate again</title></head>
            <body style="font-family:sans-serif;max-width:600px;margin:0 auto;padding:20px;color:#1a1a1a;">
              <h2 style="color:#FF2D55;">You are eligible to donate blood again</h2>
              <p>%s, your 90-day cooldown has ended. If you are in good health and willing to donate, you will receive alerts when a nearby hospital needs your blood group.</p>
              <p>You can check your current eligibility status and update your availability from your profile.</p>
              <a href="%s/donor" style="display:inline-block;background:#FF2D55;color:#fff;padding:12px 24px;border-radius:8px;text-decoration:none;font-weight:bold;margin:16px 0;">
                View profile
              </a>
              <hr style="margin:24px 0;border:none;border-top:1px solid #eee;">
              <p style="font-size:12px;color:#888;">GoldenHour — urgent blood donor coordination platform.
                <a href="%s">Unsubscribe</a>
              </p>
            </body>
            </html>
            """.formatted(donorName, appBaseUrl, unsubscribeUrl);
    }

    public static String acceptedConfirmationBody(String donorName, String hospitalName, String hospitalAddress,
                                                   String hospitalPhone, java.time.LocalDateTime reachDeadline,
                                                   String appBaseUrl, String unsubscribeUrl) {
        String deadline = reachDeadline != null
                ? reachDeadline.format(java.time.format.DateTimeFormatter.ofPattern("dd MMM yyyy, h:mm a"))
                : "as soon as possible";
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head><meta charset="UTF-8"><title>Donation commitment confirmed</title></head>
            <body style="font-family:sans-serif;max-width:600px;margin:0 auto;padding:20px;color:#1a1a1a;">
              <h2 style="color:#FF2D55;">Your donation commitment is confirmed</h2>
              <p>%s, you have accepted a blood donation request. Please go to the hospital before the deadline.</p>
              <table style="width:100%%;border-collapse:collapse;margin:16px 0;">
                <tr><td style="padding:8px;color:#666;">Hospital</td>
                    <td style="padding:8px;font-weight:bold;">%s</td></tr>
                <tr><td style="padding:8px;color:#666;">Address</td>
                    <td style="padding:8px;">%s</td></tr>
                <tr><td style="padding:8px;color:#666;">Contact</td>
                    <td style="padding:8px;">%s</td></tr>
                <tr><td style="padding:8px;color:#666;">Please arrive by</td>
                    <td style="padding:8px;font-weight:bold;">%s</td></tr>
              </table>
              <p style="color:#555;">If you are no longer able to donate, please withdraw your commitment from the app as soon as possible so the hospital can find another donor.</p>
              <a href="%s/donor/nearby" style="display:inline-block;background:#FF2D55;color:#fff;padding:12px 24px;border-radius:8px;text-decoration:none;font-weight:bold;margin:16px 0;">
                Manage commitment
              </a>
              <hr style="margin:24px 0;border:none;border-top:1px solid #eee;">
              <p style="font-size:12px;color:#888;">GoldenHour — urgent blood donor coordination platform.
                <a href="%s">Unsubscribe</a>
              </p>
            </body>
            </html>
            """.formatted(donorName, hospitalName, hospitalAddress, hospitalPhone, deadline, appBaseUrl, unsubscribeUrl);
    }

    public static String hospitalDonorAcceptedBody(String donorFirstName, String bloodGroup,
                                                    String reachDeadline, String appBaseUrl) {
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head><meta charset="UTF-8"><title>Donor accepted your request</title></head>
            <body style="font-family:sans-serif;max-width:600px;margin:0 auto;padding:20px;color:#1a1a1a;">
              <h2 style="color:#FF2D55;">A donor has accepted your blood request</h2>
              <table style="width:100%%;border-collapse:collapse;margin:16px 0;">
                <tr><td style="padding:8px;color:#666;">Donor first name</td>
                    <td style="padding:8px;font-weight:bold;">%s</td></tr>
                <tr><td style="padding:8px;color:#666;">Blood group</td>
                    <td style="padding:8px;font-weight:bold;">%s</td></tr>
                <tr><td style="padding:8px;color:#666;">Committed to arrive by</td>
                    <td style="padding:8px;">%s</td></tr>
              </table>
              <p style="color:#555;">Full contact details are available in your GoldenHour dashboard once the donor accepts. Please ensure your staff is ready to receive the donor and complete the donation process.</p>
              <a href="%s/hospital" style="display:inline-block;background:#FF2D55;color:#fff;padding:12px 24px;border-radius:8px;text-decoration:none;font-weight:bold;margin:16px 0;">
                View request tracker
              </a>
              <hr style="margin:24px 0;border:none;border-top:1px solid #eee;">
              <p style="font-size:12px;color:#888;">GoldenHour — urgent blood donor coordination platform.</p>
            </body>
            </html>
            """.formatted(donorFirstName, bloodGroup, reachDeadline, appBaseUrl);
    }

    public static String requestFilledBody(String hospitalName, int unitsNeeded, String appBaseUrl) {
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head><meta charset="UTF-8"><title>Blood request filled</title></head>
            <body style="font-family:sans-serif;max-width:600px;margin:0 auto;padding:20px;color:#1a1a1a;">
              <h2 style="color:#FF2D55;">Your blood request has been filled</h2>
              <p>%s, all %d donor slot(s) for your request have been accepted. No further alerts will be sent for this request.</p>
              <p>Please confirm each donation in GoldenHour after it takes place so donors receive credit and their cooldown is recorded correctly.</p>
              <a href="%s/hospital" style="display:inline-block;background:#FF2D55;color:#fff;padding:12px 24px;border-radius:8px;text-decoration:none;font-weight:bold;margin:16px 0;">
                Confirm donations
              </a>
              <hr style="margin:24px 0;border:none;border-top:1px solid #eee;">
              <p style="font-size:12px;color:#888;">GoldenHour — urgent blood donor coordination platform.</p>
            </body>
            </html>
            """.formatted(hospitalName, unitsNeeded, appBaseUrl);
    }

    public static String hospitalApprovedBody(String hospitalName, String appBaseUrl) {
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head><meta charset="UTF-8"><title>Hospital verified</title></head>
            <body style="font-family:sans-serif;max-width:600px;margin:0 auto;padding:20px;color:#1a1a1a;">
              <h2 style="color:#FF2D55;">%s has been verified on GoldenHour</h2>
              <p>Your hospital registration has been reviewed and approved. You can now post blood requests and coordinate with donors in Ongole and surrounding areas.</p>
              <a href="%s/hospital" style="display:inline-block;background:#FF2D55;color:#fff;padding:12px 24px;border-radius:8px;text-decoration:none;font-weight:bold;margin:16px 0;">
                Go to dashboard
              </a>
              <hr style="margin:24px 0;border:none;border-top:1px solid #eee;">
              <p style="font-size:12px;color:#888;">GoldenHour — urgent blood donor coordination platform.</p>
            </body>
            </html>
            """.formatted(hospitalName, appBaseUrl);
    }

    public static String hospitalRejectedBody(String hospitalName, String reason, String appBaseUrl) {
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head><meta charset="UTF-8"><title>Hospital registration — action required</title></head>
            <body style="font-family:sans-serif;max-width:600px;margin:0 auto;padding:20px;color:#1a1a1a;">
              <h2 style="color:#FF2D55;">Registration review outcome — %s</h2>
              <p>Your hospital registration could not be approved at this time.</p>
              <p><strong>Reason:</strong> %s</p>
              <p>If you believe this is an error, or if you have additional documentation, please contact the GoldenHour support team at support@goldenhour.in with your hospital registration number.</p>
              <a href="%s/hospital" style="display:inline-block;background:#FF2D55;color:#fff;padding:12px 24px;border-radius:8px;text-decoration:none;font-weight:bold;margin:16px 0;">
                Go to dashboard
              </a>
              <hr style="margin:24px 0;border:none;border-top:1px solid #eee;">
              <p style="font-size:12px;color:#888;">GoldenHour — urgent blood donor coordination platform.</p>
            </body>
            </html>
            """.formatted(hospitalName, reason, appBaseUrl);
    }

    /** Package-private: used by EmailOutboxProcessor to format blood group labels. */
    static String bloodGroupLabelPublic(com.lifelink.entity.BloodGroup bg) {
        return bloodGroupLabel(bg);
    }

    private static String bloodGroupLabel(com.lifelink.entity.BloodGroup bg) {
        return switch (bg) {
            case A_POSITIVE  -> "A+";
            case A_NEGATIVE  -> "A-";
            case B_POSITIVE  -> "B+";
            case B_NEGATIVE  -> "B-";
            case AB_POSITIVE -> "AB+";
            case AB_NEGATIVE -> "AB-";
            case O_POSITIVE  -> "O+";
            case O_NEGATIVE  -> "O-";
        };
    }
}
