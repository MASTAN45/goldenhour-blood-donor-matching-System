package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.*;
import com.lifelink.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * PRODUCT BEHAVIOUR: creating an O- blood request must queue REQUEST_ALERT_*
 * emails only for donors whose blood group is compatible with O-.
 *
 * O- is the universal donor → only O- donors receive alerts for an O- request
 * (RequestAlertEmailService.createAlertsForRequest with exactGroupOnly=true on wave 0).
 *
 * NOT TESTED HERE (documented in docs/TESTING.md):
 *   - Expansion wave to compatible non-exact groups (scheduled delay)
 *   - EmailOutboxProcessor actually sending via LogEmailSender (async)
 *   - Daily budget cap, 24 h / 7 d per-donor caps
 *
 * PRODUCT BUG documented in docs/TESTING.md:
 *   - New donors have emailVerified=false by default; this test forces emailVerified=true
 *     via the repository to isolate the email-alert logic from the missing
 *     email-verification flow. Fix: implement email verification endpoint.
 */
public class EmailAlertTest extends AbstractIntegrationTest {

    @Autowired ObjectMapper json;
    @Autowired UserRepository users;
    @Autowired EmailOutboxRepository emailOutbox;
    @Autowired HospitalRepository hospitals;

    /** Simulate email verification (workaround until /auth/verify-email endpoint exists). */
    private void forceEmailVerified(String email) {
        users.findByEmail(email.toLowerCase()).ifPresent(u -> {
            u.setEmailVerified(true);
            users.save(u);
        });
    }

    /** Simulate hospital verification (hospitals must be verified to post requests). */
    private void forceHospitalVerified(String email) {
        users.findByEmail(email.toLowerCase()).ifPresent(u -> {
            hospitals.findFirstByUser_Id(u.getId()).ifPresent(h -> {
                h.setVerified(true);
                hospitals.save(h);
            });
        });
    }

    private String registerHospitalAndGetToken() throws Exception {
        Map<String, Object> h = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        String token = authHelper.registerAndLoginHospital(h);
        forceHospitalVerified((String) h.get("email"));
        return token;
    }

    @Test
    public void oNegativeRequest_queuesAlertOnlyForONegativeDonors() throws Exception {
        // Arrange: hospital
        String hospitalToken = registerHospitalAndGetToken();

        // Arrange: O- donor — email-verified so alert filters pass
        String oNegEmail = testData.uniqueEmail();
        Map<String, Object> oNegDonor = testData.eligibleDonor(oNegEmail, testData.uniquePhone(), "O_NEGATIVE");
        mvc.perform(post("/api/v1/auth/register/donor")
                        .contentType("application/json")
                        .content(json.writeValueAsString(oNegDonor)))
                .andExpect(status().isCreated());
forceEmailVerified(oNegEmail);
        String oNegToken = authHelper.login(oNegEmail, (String) oNegDonor.get("password"));
        authHelper.updateLocation(oNegToken, 15.5057, 80.0499);

        // Arrange: A+ donor — incompatible with O- request
        String aPosEmail = testData.uniqueEmail();
        Map<String, Object> aPosDonor = testData.eligibleDonor(aPosEmail, testData.uniquePhone(), "A_POSITIVE");
        mvc.perform(post("/api/v1/auth/register/donor")
                        .contentType("application/json")
                        .content(json.writeValueAsString(aPosDonor)))
                .andExpect(status().isCreated());
forceEmailVerified(aPosEmail);
        String aPosToken = authHelper.login(aPosEmail, (String) aPosDonor.get("password"));
        authHelper.updateLocation(aPosToken, 15.5057, 80.0499);

        // Act: hospital creates O- CRITICAL request
        Map<String, Object> requestBody = Map.of(
                "bloodGroup", "O_NEGATIVE",
                "units", 1,
                "urgency", "CRITICAL",
                "patientName", "Patient A",
                "latitude", 15.5057,
                "longitude", 80.0499
        );
        mvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + hospitalToken)
                        .contentType("application/json")
                        .content(json.writeValueAsString(requestBody)))
                .andExpect(status().isCreated());

        // Assert: O- donor has a REQUEST_ALERT_CRITICAL in outbox
        List<EmailOutbox> outboxRows = emailOutbox.findAllWithUser();
        List<EmailOutbox> requestAlerts = outboxRows.stream()
                .filter(e -> e.getEmailType() == EmailType.REQUEST_ALERT_CRITICAL
                          || e.getEmailType() == EmailType.REQUEST_ALERT_URGENT
                          || e.getEmailType() == EmailType.REQUEST_ALERT_ROUTINE)
                .toList();

        List<String> alertedEmails = requestAlerts.stream()
                .map(e -> e.getUser().getEmail())
                .toList();

        assertThat(alertedEmails)
                .as("O- donor must receive a request-alert email")
                .contains(oNegEmail.toLowerCase());

        assertThat(alertedEmails)
                .as("A+ donor must NOT receive an alert for an O- request (incompatible)")
                .doesNotContain(aPosEmail.toLowerCase());

        // All alerts should be PENDING (not sent yet)
        requestAlerts.forEach(e ->
                assertThat(e.getStatus())
                        .as("Alert for %s must be PENDING", e.getUser().getEmail())
                        .isEqualTo(EmailStatus.PENDING));
    }

    @Test
    public void hospitalRegistration_withTypeOther_succeeds() throws Exception {
        // Spec 0.2: HospitalType.OTHER must be accepted end-to-end
        Map<String, Object> req = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        req.put("type", "OTHER");

        mvc.perform(post("/api/v1/auth/register/hospital")
                        .contentType("application/json")
                        .content(json.writeValueAsString(req)))
                .andExpect(status().isCreated());
    }
}
