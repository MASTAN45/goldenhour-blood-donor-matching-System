package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.*;
import com.lifelink.repository.EmailOutboxRepository;
import com.lifelink.repository.HospitalRepository;
import com.lifelink.repository.UserRepository;
import com.lifelink.email.EmailOutboxProcessor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class EmailPipelineIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private EmailOutboxRepository outbox;

    @Autowired
    private EmailOutboxProcessor outboxProcessor;

    @Autowired
    private HospitalRepository hospitals;

    @Autowired
    private UserRepository users;

    @Autowired
    private ObjectMapper json;

    @Test
    @DisplayName("Complete email pipeline: registration, forgot-password, blood request queuing, and worker SENT transition")
    public void testEmailPipelineEndToEnd() throws Exception {
        // 1. Donor registration queues welcome email
        String donorEmail = testData.uniqueEmail();
        String donorPhone = testData.uniquePhone();
        Map<String, Object> donorReq = testData.eligibleDonor(donorEmail, donorPhone, "O_NEGATIVE");

        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json")
                .content(json.writeValueAsString(donorReq)))
                .andExpect(status().isCreated());

        List<EmailOutbox> welcomeEmails = outbox.findAllWithUser().stream()
                .filter(e -> e.getEmailType() == EmailType.DONOR_WELCOME)
                .toList();
        assertThat(welcomeEmails).isNotEmpty();
        EmailOutbox welcome = welcomeEmails.get(0);
        assertThat(welcome.getStatus()).isEqualTo(EmailStatus.PENDING);
        assertThat(welcome.getUser().getEmail()).isEqualTo(donorEmail);

        // 2. Forgot-password queues password reset email
        mvc.perform(post("/api/v1/auth/password/forgot")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", donorEmail))))
                .andExpect(status().isAccepted());

        List<EmailOutbox> resetEmails = outbox.findAllWithUser().stream()
                .filter(e -> e.getEmailType() == EmailType.PASSWORD_RESET_REQUEST)
                .toList();
        assertThat(resetEmails).isNotEmpty();
        EmailOutbox reset = resetEmails.get(0);
        assertThat(reset.getStatus()).isEqualTo(EmailStatus.PENDING);
        assertThat(reset.getUser().getEmail()).isEqualTo(donorEmail);

        // Set donor location so they match hospital radius
        String donorToken = authHelper.login(donorEmail, "StrongPass123!");
        authHelper.updateLocation(donorToken, 15.5057, 80.0499);

        // 3. Blood request queues alert email for matching donor
        Map<String, Object> hospitalReq = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        String hospitalToken = authHelper.registerAndLoginHospital(hospitalReq);

        // Verify hospital so it can create requests
        User hospitalUser = users.findByEmail((String) hospitalReq.get("email")).orElseThrow();
        Hospital hospital = hospitals.findFirstByUser_Id(hospitalUser.getId()).orElseThrow();
        hospital.setVerified(true);
        hospitals.save(hospital);

        Map<String, Object> createReq = Map.of(
                "patientName", "Confidential Patient",
                "bloodGroup", "O_NEGATIVE",
                "component", "WHOLE_BLOOD",
                "units", 2,
                "urgency", "CRITICAL",
                "notes", "Urgent surgery"
        );

        mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + hospitalToken)
                .contentType("application/json")
                .content(json.writeValueAsString(createReq)))
                .andExpect(status().isCreated());

        List<EmailOutbox> alertEmails = outbox.findAllWithUser().stream()
                .filter(e -> e.getEmailType() == EmailType.REQUEST_ALERT_CRITICAL
                          || e.getEmailType() == EmailType.REQUEST_ALERT_URGENT
                          || e.getEmailType() == EmailType.REQUEST_ALERT_ROUTINE)
                .toList();
        assertThat(alertEmails).isNotEmpty();
        EmailOutbox alert = alertEmails.get(0);
        assertThat(alert.getStatus()).isEqualTo(EmailStatus.PENDING);
        assertThat(alert.getUser().getEmail()).isEqualTo(donorEmail);

        // 4. Worker process() marks them all SENT
        outboxProcessor.process();

        List<EmailOutbox> allAfterProcessing = outbox.findAllWithUser();
        assertThat(allAfterProcessing).isNotEmpty();
        for (EmailOutbox item : allAfterProcessing) {
            assertThat(item.getStatus()).isEqualTo(EmailStatus.SENT);
            assertThat(item.getSentAt()).isNotNull();
        }

        // All emails processed successfully
    }
}
