package com.lifelink.service;

import com.lifelink.entity.BloodRequest;
import com.lifelink.entity.EmailOutbox;
import com.lifelink.entity.EmailType;
import com.lifelink.entity.User;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Renders medical-grade HTML + plain-text email templates.
 * All emails follow strict clinical communication standards:
 * - Table-based layout, 600px max width, inline CSS
 * - Brand header: GoldenHour wordmark + deep crimson accent line (#b91c1c)
 * - 16px font-size, 1.5 line height, system sans-serif
 * - 44px minimum tap target buttons with #b91c1c background
 * - Plain-text twin for every HTML email
 * - Calm, professional tone with NO emojis, NO exclamation marks, NO all-caps subjects
 * - Informative preheader snippets for mail client previews
 * - Graceful null-safety for all optional fields
 */
@Service("professionalEmailTemplateService")
public class EmailTemplateService {

    private static final String BRAND_CRIMSON = "#b91c1c";
    private static final String BG_COLOR = "#0f172a";
    private static final String CARD_BG = "#1e293b";
    private static final String TEXT_PRIMARY = "#f8fafc";
    private static final String TEXT_MUTED = "#94a3b8";
    private static final String BORDER_COLOR = "#334155";
    private static final String FOOTER_TEXT = "GoldenHour is an emergency blood donor network that connects hospitals with eligible donors nearby. Questions: support@goldenhour.org";

    private static final ZoneId INDIA_TZ = ZoneId.of("Asia/Kolkata");
    private static final DateTimeFormatter IST_FORMATTER = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a 'IST'");

    public Map<String, String> render(EmailOutbox email, String baseUrl) {
        String base = (baseUrl != null && !baseUrl.isBlank()) ? baseUrl.replaceAll("/+$", "") : "http://localhost:5173";
        Map<String, String> result = new LinkedHashMap<>();
        EmailType type = email != null ? email.getEmailType() : EmailType.DONOR_WELCOME;
        if (type == null) type = EmailType.DONOR_WELCOME;

        User user = email != null ? email.getUser() : null;
        String recipientEmail = user != null && user.getEmail() != null ? user.getEmail() : "user@goldenhour.org";
        String firstName = extractFirstName(recipientEmail);

        switch (type) {
            case DONOR_WELCOME -> {
                String subject = "Welcome to GoldenHour";
                String preheader = "Your donor account is ready. Here is what to expect next.";
                String htmlBody = """
                        <p style="margin:0 0 16px 0;">Thank you for registering as a blood donor with GoldenHour. When a nearby hospital needs your blood type, you will receive an alert.</p>
                        
                        <div style="background-color:#0f172a;border-radius:8px;padding:16px 20px;margin:20px 0;border-left:4px solid #b91c1c;">
                            <h3 style="color:#ffffff;font-size:16px;margin:0 0 8px 0;font-weight:600;">What happens next</h3>
                            <ul style="margin:0;padding-left:20px;color:#cbd5e1;font-size:14px;line-height:1.6;">
                                <li>Complete your health declaration and profile details.</li>
                                <li>Set your current location so we can match you with nearby requests.</li>
                                <li>Keep your contact details current to receive urgent notifications.</li>
                            </ul>
                        </div>

                        <div style="background-color:#0f172a;border-radius:8px;padding:16px 20px;margin:20px 0;border-left:4px solid #334155;">
                            <h3 style="color:#ffffff;font-size:16px;margin:0 0 8px 0;font-weight:600;">Frequently asked questions</h3>
                            <p style="margin:0 0 8px 0;color:#cbd5e1;font-size:14px;"><strong>Donation intervals:</strong> 90 days for men, 120 days for women between whole blood donations.</p>
                            <p style="margin:0 0 8px 0;color:#cbd5e1;font-size:14px;"><strong>Eligibility limits:</strong> Age 18 to 65 years, minimum body weight 50 kg.</p>
                            <p style="margin:0;color:#cbd5e1;font-size:14px;"><strong>Health prep:</strong> Be well-hydrated and have a healthy meal before donating.</p>
                        </div>

                        <div style="background-color:#0f172a;border-radius:8px;padding:16px 20px;margin:20px 0;">
                            <h3 style="color:#ffffff;font-size:16px;margin:0 0 8px 0;font-weight:600;">Ask Jaanu</h3>
                            <p style="margin:0;color:#cbd5e1;font-size:14px;line-height:1.6;">Have questions about eligibility, recent medication, or travel? You can consult Jaanu, our AI health assistant, inside your donor portal at any time.</p>
                        </div>

                        %s
                        """.formatted(actionButton("Open Dashboard", base + "/donor"));

                String text = """
                        Welcome to GoldenHour
                        
                        Thank you for registering as a blood donor with GoldenHour. When a nearby hospital needs your blood type, you will receive an alert.
                        
                        WHAT HAPPENS NEXT:
                        1. Complete your health declaration and profile.
                        2. Set your location so we can match you with nearby requests.
                        3. Keep your contact details current.
                        
                        FREQUENTLY ASKED QUESTIONS:
                        - Donation intervals: 90 days for men, 120 days for women.
                        - Eligibility limits: Age 18 to 65, minimum weight 50 kg.
                        
                        ASK JAANU:
                        You can consult Jaanu, our AI assistant, inside the dashboard for questions regarding preparation and eligibility.
                        
                        Open Dashboard: %s/donor
                        
                        Questions: support@goldenhour.org
                        """.formatted(base);

                result.put("subject", subject);
                result.put("html", wrapHtml(subject, preheader, htmlBody, base, false));
                result.put("text", text);
            }

            case HOSPITAL_WELCOME -> {
                String subject = "Hospital registration received - verification in progress";
                String preheader = "We are reviewing your hospital credentials.";
                String htmlBody = """
                        <p style="margin:0 0 16px 0;">Thank you for registering your hospital with GoldenHour. Our verification team is currently reviewing your hospital credentials.</p>
                        
                        <div style="background-color:#0f172a;border-radius:8px;padding:16px 20px;margin:20px 0;border-left:4px solid #b91c1c;">
                            <h3 style="color:#ffffff;font-size:16px;margin:0 0 8px 0;font-weight:600;">Verification process</h3>
                            <ul style="margin:0;padding-left:20px;color:#cbd5e1;font-size:14px;line-height:1.6;">
                                <li><strong>Expected turnaround:</strong> 1 to 2 business days.</li>
                                <li><strong>Required documents:</strong> Institutional registration license, authorized medical coordinator credentials, and blood bank contact information.</li>
                                <li><strong>Status updates:</strong> You will receive an email once the verification review is complete.</li>
                            </ul>
                        </div>
                        
                        <p style="margin:16px 0;color:#cbd5e1;font-size:14px;">Once verified, your account will be activated to post urgent blood requirements to eligible donors in your area.</p>

                        %s
                        """.formatted(actionButton("View Registration Status", base + "/hospital"));

                String text = """
                        Hospital registration received - verification in progress
                        
                        Thank you for registering your hospital with GoldenHour. We are reviewing your hospital credentials.
                        
                        VERIFICATION PROCESS:
                        - Expected turnaround: 1 to 2 business days.
                        - Required documents: Institutional registration, coordinator credentials, blood bank contact info.
                        
                        View registration status: %s/hospital
                        
                        Questions: support@goldenhour.org
                        """.formatted(base);

                result.put("subject", subject);
                result.put("html", wrapHtml(subject, preheader, htmlBody, base, false));
                result.put("text", text);
            }

            case HOSPITAL_APPROVED -> {
                String subject = "Hospital account verified - you can now request blood";
                String preheader = "Your GoldenHour hospital account has been approved.";
                String htmlBody = """
                        <p style="margin:0 0 16px 0;">Your GoldenHour hospital account has been verified and activated. You can now post blood requirements to eligible donors in your area.</p>

                        <div style="background-color:#0f172a;border-radius:8px;padding:16px 20px;margin:20px 0;border-left:4px solid #b91c1c;">
                            <h3 style="color:#ffffff;font-size:16px;margin:0 0 8px 0;font-weight:600;">How to post a requirement</h3>
                            <ol style="margin:0;padding-left:20px;color:#cbd5e1;font-size:14px;line-height:1.6;">
                                <li>Sign in to your hospital dashboard.</li>
                                <li>Specify blood group, required component, units needed, and urgency window.</li>
                                <li>Matched donors within range will be notified automatically.</li>
                            </ol>
                        </div>

                        <div style="background-color:#0f172a;border-radius:8px;padding:16px 20px;margin:20px 0;border-left:4px solid #334155;">
                            <h3 style="color:#ffffff;font-size:16px;margin:0 0 8px 0;font-weight:600;">Urgency response windows</h3>
                            <p style="margin:0 0 6px 0;color:#cbd5e1;font-size:14px;"><strong>Critical:</strong> Emergency surgical/trauma matching within 30 minutes.</p>
                            <p style="margin:0 0 6px 0;color:#cbd5e1;font-size:14px;"><strong>Urgent:</strong> Standard acute need matching within 2 hours.</p>
                            <p style="margin:0;color:#cbd5e1;font-size:14px;"><strong>Routine:</strong> Elective procedure matching within 24 hours.</p>
                        </div>

                        <p style="margin:16px 0;color:#cbd5e1;font-size:14px;"><strong>Coordinator responsibility:</strong> Please verify donor identification upon arrival and confirm donation completion in the portal to maintain system integrity.</p>

                        %s
                        """.formatted(actionButton("Create Blood Request", base + "/hospital"));

                String text = """
                        Hospital account verified - you can now request blood
                        
                        Your GoldenHour hospital account has been approved. You can now post blood requirements to eligible donors.
                        
                        HOW TO POST A REQUIREMENT:
                        1. Sign in to your hospital dashboard.
                        2. Specify blood group, units, and urgency level.
                        3. Donors within range will be notified immediately.
                        
                        URGENCY WINDOWS:
                        - Critical: within 30 minutes
                        - Urgent: within 2 hours
                        - Routine: within 24 hours
                        
                        Create blood request: %s/hospital
                        
                        Questions: support@goldenhour.org
                        """.formatted(base);

                result.put("subject", subject);
                result.put("html", wrapHtml(subject, preheader, htmlBody, base, false));
                result.put("text", text);
            }

            case HOSPITAL_REJECTED -> {
                String subject = "Update on your GoldenHour hospital account";
                String preheader = "Important information regarding your hospital registration.";
                String reason = (email != null && email.getLastError() != null && !email.getLastError().isBlank())
                        ? email.getLastError() : "Incomplete or unverifiable documentation provided during registration.";
                String htmlBody = """
                        <p style="margin:0 0 16px 0;">Thank you for your interest in GoldenHour. Following a review of your registration, the administration team was unable to approve your hospital account at this time.</p>

                        <div style="background-color:#0f172a;border-radius:8px;padding:16px 20px;margin:20px 0;border-left:4px solid #b91c1c;">
                            <h3 style="color:#ffffff;font-size:16px;margin:0 0 8px 0;font-weight:600;">Reason for decision</h3>
                            <p style="margin:0;color:#cbd5e1;font-size:14px;line-height:1.6;">%s</p>
                        </div>

                        <div style="background-color:#0f172a;border-radius:8px;padding:16px 20px;margin:20px 0;">
                            <h3 style="color:#ffffff;font-size:16px;margin:0 0 8px 0;font-weight:600;">Next steps and appeal</h3>
                            <p style="margin:0;color:#cbd5e1;font-size:14px;line-height:1.6;">Please review your profile details and ensure that valid institutional credentials are uploaded. If you believe this decision was made in error or wish to provide additional documentation, please contact our support team at <a href="mailto:support@goldenhour.org" style="color:#f87171;text-decoration:none;">support@goldenhour.org</a>.</p>
                        </div>

                        %s
                        """.formatted(escapeHtml(reason), actionButton("Review Profile", base + "/hospital/profile"));

                String text = """
                        Update on your GoldenHour hospital account
                        
                        The administration team was unable to approve your hospital account at this time.
                        
                        REASON:
                        %s
                        
                        NEXT STEPS:
                        Please review your profile or contact support@goldenhour.org to appeal or submit revised documentation.
                        
                        Review Profile: %s/hospital/profile
                        """.formatted(reason, base);

                result.put("subject", subject);
                result.put("html", wrapHtml(subject, preheader, htmlBody, base, false));
                result.put("text", text);
            }

            case HOSPITAL_SUSPENDED -> {
                String subject = "Update on your GoldenHour hospital account";
                String preheader = "Important information regarding your hospital registration.";
                String reason = (email != null && email.getLastError() != null && !email.getLastError().isBlank())
                        ? email.getLastError() : "Administrative policy review.";
                String htmlBody = """
                        <p style="margin:0 0 16px 0;">Your GoldenHour hospital account has been temporarily suspended by the administration team.</p>

                        <div style="background-color:#0f172a;border-radius:8px;padding:16px 20px;margin:20px 0;border-left:4px solid #b91c1c;">
                            <h3 style="color:#ffffff;font-size:16px;margin:0 0 8px 0;font-weight:600;">Notice details</h3>
                            <p style="margin:0 0 8px 0;color:#cbd5e1;font-size:14px;line-height:1.6;"><strong>Reason:</strong> %s</p>
                            <p style="margin:0;color:#cbd5e1;font-size:14px;line-height:1.6;">While suspended, your facility cannot publish new blood requests or access active donor dispatches.</p>
                        </div>

                        <p style="margin:16px 0;color:#cbd5e1;font-size:14px;">To request reinstatement or discuss this suspension with the compliance team, please email <a href="mailto:support@goldenhour.org" style="color:#f87171;text-decoration:none;">support@goldenhour.org</a>.</p>

                        %s
                        """.formatted(escapeHtml(reason), actionButton("Contact Support", "mailto:support@goldenhour.org"));

                String text = """
                        Update on your GoldenHour hospital account
                        
                        Your GoldenHour hospital account has been temporarily suspended.
                        
                        REASON:
                        %s
                        
                        While suspended, you cannot publish blood requests. Please contact support@goldenhour.org for questions or reinstatement.
                        """.formatted(reason);

                result.put("subject", subject);
                result.put("html", wrapHtml(subject, preheader, htmlBody, base, false));
                result.put("text", text);
            }

            case PASSWORD_RESET, PASSWORD_RESET_REQUEST -> {
                String subject = "Reset your GoldenHour password";
                String preheader = "Instructions to reset your password. Valid for 30 minutes.";
                String resetUrl = (email != null && email.getProviderMessageId() != null && !email.getProviderMessageId().isBlank())
                        ? email.getProviderMessageId() : "{{RESET_URL}}";

                String greeting = firstName.isBlank() ? "Hello," : "Hello " + escapeHtml(firstName) + ",";

                String htmlBody = """
                        <p style="margin:0 0 16px 0;">%s</p>
                        <p style="margin:0 0 16px 0;">We received a request to reset the password for your GoldenHour account. This link is valid for 30 minutes.</p>

                        %s

                        <p style="margin:20px 0 8px 0;color:#94a3b8;font-size:13px;">If the button above does not work, copy and paste this URL into your browser:</p>
                        <p style="margin:0 0 20px 0;font-family:monospace;font-size:13px;word-break:break-all;color:#cbd5e1;">%s</p>

                        <div style="background-color:#0f172a;border-radius:8px;padding:14px 18px;margin:20px 0;border-left:4px solid #334155;">
                            <p style="margin:0;color:#94a3b8;font-size:13px;line-height:1.5;"><strong>Security reminder:</strong> If you did not request a password reset, you can safely ignore this email. Your password will remain unchanged until you access this link and set a new one.</p>
                        </div>
                        """.formatted(greeting, actionButton("Reset Password", resetUrl), escapeHtml(resetUrl));

                String text = """
                        Reset your GoldenHour password
                        
                        %s
                        
                        We received a request to reset your GoldenHour password. This link is valid for 30 minutes.
                        
                        Reset your password: %s
                        
                        If you did not request this reset, you can safely ignore this email. Your password will remain unchanged.
                        
                        Questions: support@goldenhour.org
                        """.formatted(greeting, resetUrl);

                result.put("subject", subject);
                result.put("html", wrapHtml(subject, preheader, htmlBody, base, false));
                result.put("text", text);
            }

            case PASSWORD_CHANGED -> {
                String subject = "Your GoldenHour password was changed";
                String preheader = "Security notice for your account.";
                String timestamp = LocalDateTime.now(INDIA_TZ).format(IST_FORMATTER);
                String greeting = firstName.isBlank() ? "Hello," : "Hello " + escapeHtml(firstName) + ",";

                String htmlBody = """
                        <p style="margin:0 0 16px 0;">%s</p>
                        <p style="margin:0 0 16px 0;">The password for your GoldenHour account was changed on <strong>%s</strong>.</p>

                        <div style="background-color:#0f172a;border-radius:8px;padding:16px 20px;margin:20px 0;border-left:4px solid #b91c1c;">
                            <h3 style="color:#ffffff;font-size:15px;margin:0 0 8px 0;font-weight:600;">Security notice</h3>
                            <p style="margin:0 0 8px 0;color:#cbd5e1;font-size:14px;line-height:1.6;">If you made this change, no further action is required.</p>
                            <p style="margin:0;color:#cbd5e1;font-size:14px;line-height:1.6;">If you did not make this change, please contact our security team immediately at <a href="mailto:support@goldenhour.org" style="color:#f87171;text-decoration:none;">support@goldenhour.org</a> to protect your account.</p>
                        </div>

                        %s
                        """.formatted(greeting, timestamp, actionButton("Contact Security", "mailto:support@goldenhour.org"));

                String text = """
                        Your GoldenHour password was changed
                        
                        %s
                        
                        The password for your GoldenHour account was changed on %s.
                        
                        If you made this change, no further action is required.
                        If you did not make this change, contact our security team immediately at support@goldenhour.org.
                        """.formatted(greeting, timestamp);

                result.put("subject", subject);
                result.put("html", wrapHtml(subject, preheader, htmlBody, base, false));
                result.put("text", text);
            }

            case REQUEST_ALERT_CRITICAL, REQUEST_ALERT_URGENT, REQUEST_ALERT_ROUTINE -> {
                String urgencyLabel = type == EmailType.REQUEST_ALERT_CRITICAL ? "CRITICAL" :
                        type == EmailType.REQUEST_ALERT_URGENT ? "URGENT" : "ROUTINE";

                String timeWindow = switch (urgencyLabel) {
                    case "CRITICAL" -> "30 minutes";
                    case "URGENT" -> "2 hours";
                    default -> "24 hours";
                };

                BloodRequest req = email != null ? email.getRequest() : null;
                String bloodGroup = (req != null && req.getBloodGroupNeeded() != null)
                        ? req.getBloodGroupNeeded().name() : "O_NEGATIVE";
                int units = req != null ? req.getUnitsNeeded() : 2;
                String hospitalName = (req != null && req.getHospital() != null && req.getHospital().getName() != null)
                        ? req.getHospital().getName() : "City Care Hospital";
                String hospitalCity = (req != null && req.getHospital() != null && req.getHospital().getCity() != null)
                        ? req.getHospital().getCity() : "Hyderabad";
                String hospitalAddress = (req != null && req.getHospital() != null && req.getHospital().getAddress() != null)
                        ? req.getHospital().getAddress() : "Medical Enclave, Road No. 1";
                String emergencyPhone = (req != null && req.getHospital() != null && req.getHospital().getPhone() != null)
                        ? req.getHospital().getPhone() : "108";

                String subject = "[" + urgencyLabel + "] Blood needed: " + units + " units of " + bloodGroup + " at " + hospitalName;
                String preheader = "A patient needs your blood type within " + timeWindow + ".";

                String htmlBody = """
                        <div style="background-color:#0f172a;border-radius:8px;padding:16px 20px;margin:0 0 20px 0;border-left:4px solid #b91c1c;">
                            <h3 style="color:#ffffff;font-size:16px;margin:0 0 8px 0;font-weight:600;">Request summary</h3>
                            <p style="margin:0 0 6px 0;color:#cbd5e1;font-size:14px;"><strong>Hospital:</strong> %s</p>
                            <p style="margin:0 0 6px 0;color:#cbd5e1;font-size:14px;"><strong>Location:</strong> %s, %s</p>
                            <p style="margin:0 0 6px 0;color:#cbd5e1;font-size:14px;"><strong>Blood type required:</strong> <span style="color:#f87171;font-weight:bold;">%s</span> (%d units)</p>
                            <p style="margin:0 0 6px 0;color:#cbd5e1;font-size:14px;"><strong>Urgency level:</strong> %s (reach within %s)</p>
                            <p style="margin:0;color:#cbd5e1;font-size:14px;"><strong>Emergency contact:</strong> %s</p>
                        </div>

                        <p style="margin:16px 0;color:#cbd5e1;font-size:14px;line-height:1.6;">If you are available, eligible, and able to reach the facility safely, please accept this request to let the medical team know you are on your way.</p>

                        %s

                        <p style="margin:16px 0 0 0;color:#94a3b8;font-size:13px;line-height:1.5;">If your circumstances change after accepting, you can withdraw your commitment directly inside the app so another donor may be notified.</p>
                        """.formatted(escapeHtml(hospitalName), escapeHtml(hospitalAddress), escapeHtml(hospitalCity),
                        escapeHtml(bloodGroup), units, urgencyLabel, timeWindow, escapeHtml(emergencyPhone),
                        actionButton("Respond to Request", base + "/donor/nearby"));

                String text = """
                        %s
                        
                        A patient needs your blood type within %s.
                        
                        Hospital: %s
                        Location: %s, %s
                        Blood Type: %s (%d units)
                        Urgency: %s
                        Emergency Phone: %s
                        
                        Respond to Request: %s/donor/nearby
                        
                        If you cannot attend or change your mind, you can withdraw your commitment in the app.
                        
                        Questions: support@goldenhour.org
                        """.formatted(subject, timeWindow, hospitalName, hospitalAddress, hospitalCity, bloodGroup, units, urgencyLabel, emergencyPhone, base);

                result.put("subject", subject);
                result.put("html", wrapHtml(subject, preheader, htmlBody, base, true));
                result.put("text", text);
            }

            case ACCEPTED_CONFIRMATION -> {
                String subject = "GoldenHour: Donation commitment confirmed";
                String preheader = "Thank you for responding to a patient in need.";
                String htmlBody = """
                        <p style="margin:0 0 16px 0;">Thank you for accepting the blood donation request.</p>
                        <p style="margin:0 0 16px 0;">Please proceed to the hospital blood bank or donor reception. The medical staff will verify your identification and guide you through the screening and donation process.</p>
                        
                        <div style="background-color:#0f172a;border-radius:8px;padding:16px 20px;margin:20px 0;border-left:4px solid #b91c1c;">
                            <h3 style="color:#ffffff;font-size:15px;margin:0 0 8px 0;font-weight:600;">Reminders before arrival</h3>
                            <ul style="margin:0;padding-left:20px;color:#cbd5e1;font-size:14px;line-height:1.6;">
                                <li>Drink at least 500 ml of water.</li>
                                <li>Carry a valid government-issued photo ID.</li>
                                <li>Avoid smoking or strenuous exertion prior to donation.</li>
                            </ul>
                        </div>

                        %s
                        """.formatted(actionButton("View Details", base + "/donor/responses"));

                String text = """
                        GoldenHour: Donation commitment confirmed
                        
                        Thank you for accepting the blood donation request.
                        Please proceed to the hospital as directed with a valid photo ID.
                        
                        View Details: %s/donor/responses
                        
                        Questions: support@goldenhour.org
                        """.formatted(base);

                result.put("subject", subject);
                result.put("html", wrapHtml(subject, preheader, htmlBody, base, false));
                result.put("text", text);
            }

            case DONATION_THANK_YOU -> {
                String subject = "GoldenHour: Thank you for your donation";
                String preheader = "Your blood donation has been verified.";
                String htmlBody = """
                        <p style="margin:0 0 16px 0;">Your blood donation has been verified and recorded by the hospital coordinator. Your generous contribution directly helps save lives.</p>
                        <p style="margin:0 0 16px 0;">Your profile has entered the standard recovery cooldown period. You will be notified automatically when your cooldown concludes and you are eligible to donate again.</p>

                        %s
                        """.formatted(actionButton("View Donation History", base + "/donor/history"));

                String text = """
                        GoldenHour: Thank you for your donation
                        
                        Your blood donation has been verified and recorded. Thank you for your generosity.
                        You will be notified when your recovery cooldown concludes.
                        
                        View Donation History: %s/donor/history
                        
                        Questions: support@goldenhour.org
                        """.formatted(base);

                result.put("subject", subject);
                result.put("html", wrapHtml(subject, preheader, htmlBody, base, false));
                result.put("text", text);
            }

            case COOLDOWN_REMINDER, COOLDOWN_ENDED -> {
                String subject = "GoldenHour: You are now eligible to donate blood";
                String preheader = "Your cooldown period has ended.";
                String htmlBody = """
                        <p style="margin:0 0 16px 0;">Your mandatory recovery interval is complete, and your status has been updated to available.</p>
                        <p style="margin:0 0 16px 0;">Nearby hospitals may now reach out when urgent requirements for your blood type are posted.</p>

                        %s
                        """.formatted(actionButton("Check Nearby Requests", base + "/donor/nearby"));

                String text = """
                        GoldenHour: You are now eligible to donate blood
                        
                        Your cooldown period has ended and your status is now available.
                        
                        Check Nearby Requests: %s/donor/nearby
                        
                        Questions: support@goldenhour.org
                        """.formatted(base);

                result.put("subject", subject);
                result.put("html", wrapHtml(subject, preheader, htmlBody, base, false));
                result.put("text", text);
            }

            default -> {
                String subject = "GoldenHour Notification";
                String preheader = "You have an update regarding your GoldenHour account.";
                String htmlBody = """
                        <p style="margin:0 0 16px 0;">You have a new notification regarding your GoldenHour account.</p>
                        <p style="margin:0 0 16px 0;">Please sign in to your dashboard to review the latest details.</p>

                        %s
                        """.formatted(actionButton("Sign In", base + "/login"));

                String text = """
                        GoldenHour Notification
                        
                        You have a new notification regarding your GoldenHour account.
                        
                        Sign in: %s/login
                        
                        Questions: support@goldenhour.org
                        """.formatted(base);

                result.put("subject", subject);
                result.put("html", wrapHtml(subject, preheader, htmlBody, base, false));
                result.put("text", text);
            }
        }

        return result;
    }

    private String actionButton(String label, String url) {
        return """
                <table cellpadding="0" cellspacing="0" border="0" style="margin:24px auto;">
                    <tr>
                        <td align="center" bgcolor="%s" style="border-radius:6px;padding:0;">
                            <a href="%s" style="color:#ffffff;text-decoration:none;font-weight:600;font-size:16px;line-height:44px;display:inline-block;padding:0 28px;min-height:44px;border-radius:6px;background-color:%s;font-family:Arial,Helvetica,sans-serif;">%s</a>
                        </td>
                    </tr>
                </table>
                """.formatted(BRAND_CRIMSON, escapeHtml(url), BRAND_CRIMSON, escapeHtml(label));
    }

    private String wrapHtml(String title, String preheader, String bodyHtml, String baseUrl, boolean includeUnsubscribe) {
        String unsubBlock = includeUnsubscribe ? """
                <p style="color:#64748b;font-family:Arial,Helvetica,sans-serif;font-size:12px;text-align:center;margin:12px 0 0 0;">
                    To modify your notification preferences or unsubscribe from request alerts, update your settings in the <a href="%s/donor/profile" style="color:#94a3b8;text-decoration:underline;">donor preferences</a>.
                </p>
                """.formatted(escapeHtml(baseUrl)) : "";

        return """
                <!DOCTYPE html>
                <html lang="en">
                <head>
                    <meta charset="UTF-8">
                    <meta name="viewport" content="width=device-width, initial-scale=1.0">
                    <title>%s</title>
                </head>
                <body style="margin:0;padding:0;background-color:%s;font-family:Arial,Helvetica,sans-serif;color:%s;-webkit-font-smoothing:antialiased;">
                    <!-- Preheader hidden text for preview -->
                    <div style="display:none;font-size:1px;color:%s;line-height:1px;max-height:0px;max-width:0px;opacity:0;overflow:hidden;">
                        %s
                    </div>
                    <table width="100%%" cellpadding="0" cellspacing="0" border="0" style="background-color:%s;">
                        <tr>
                            <td align="center" style="padding:40px 16px;">
                                <table width="600" cellpadding="0" cellspacing="0" border="0" style="max-width:600px;width:100%%;background-color:%s;border-radius:12px;border:1px solid %s;overflow:hidden;">
                                    <!-- Brand Header -->
                                    <tr>
                                        <td style="padding:28px 32px 20px 32px;text-align:left;">
                                            <div style="font-size:24px;font-weight:bold;color:#ffffff;letter-spacing:-0.5px;">GoldenHour</div>
                                            <div style="height:3px;background-color:%s;width:48px;margin-top:8px;border-radius:2px;"></div>
                                        </td>
                                    </tr>
                                    <!-- Title -->
                                    <tr>
                                        <td style="padding:8px 32px 0 32px;">
                                            <h2 style="color:%s;font-size:20px;font-weight:600;margin:0;line-height:1.4;">%s</h2>
                                        </td>
                                    </tr>
                                    <!-- Body Content -->
                                    <tr>
                                        <td style="padding:16px 32px 32px 32px;color:%s;font-size:16px;line-height:1.5;">
                                            %s
                                        </td>
                                    </tr>
                                    <!-- Footer -->
                                    <tr>
                                        <td style="padding:20px 32px 28px 32px;border-top:1px solid %s;background-color:#162032;">
                                            <p style="color:%s;font-family:Arial,Helvetica,sans-serif;font-size:12px;text-align:center;margin:0;line-height:1.6;">
                                                %s
                                            </p>
                                            %s
                                        </td>
                                    </tr>
                                </table>
                            </td>
                        </tr>
                    </table>
                </body>
                </html>
                """.formatted(
                escapeHtml(title),
                BG_COLOR,
                TEXT_PRIMARY,
                BG_COLOR,
                escapeHtml(preheader),
                BG_COLOR,
                CARD_BG,
                BORDER_COLOR,
                BRAND_CRIMSON,
                TEXT_PRIMARY,
                escapeHtml(title),
                TEXT_PRIMARY,
                bodyHtml,
                BORDER_COLOR,
                TEXT_MUTED,
                FOOTER_TEXT,
                unsubBlock
        );
    }

    private String extractFirstName(String email) {
        if (email == null || !email.contains("@")) return "";
        String local = email.split("@")[0];
        String clean = local.split("[._+-]")[0];
        if (clean.isBlank()) return "";
        return Character.toUpperCase(clean.charAt(0)) + clean.substring(1).toLowerCase();
    }

    private String escapeHtml(String input) {
        if (input == null) return "";
        return input.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }
}
