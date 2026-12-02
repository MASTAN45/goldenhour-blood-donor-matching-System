package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.email.EmailOutboxProcessor;
import com.lifelink.entity.*;
import com.lifelink.repository.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class OutboxAuditContractTest extends AbstractIntegrationTest {

    @Autowired
    private UserRepository users;

    @Autowired
    private HospitalRepository hospitals;

    @Autowired
    private EmailOutboxRepository outbox;

    @Autowired
    private PasswordResetAuditRepository resetAuditRepo;

    @Autowired
    private EmailOutboxProcessor outboxProcessor;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper json;

    private String createAdminToken() throws Exception {
        String email = "admin." + System.currentTimeMillis() + (int)(Math.random() * 10000) + "@example.org";
        User admin = User.builder()
                .email(email)
                .phone(testData.uniquePhone())
                .passwordHash(passwordEncoder.encode("AdminPass123!"))
                .role(Role.ADMIN)
                .enabled(true)
                .build();
        users.save(admin);

        String result = mvc.perform(post("/api/v1/auth/login")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", email, "password", "AdminPass123!"))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        Map<String, String> auth = json.readValue(result, Map.class);
        return auth.get("accessToken");
    }

    @Test
    @DisplayName("Prompt 5H: Flow 1 (Donor Registration) queues DONOR_WELCOME and worker transitions to SENT")
    public void testDonorRegistrationQueuesWelcomeEmail() throws Exception {
        String donorEmail = "donor." + System.currentTimeMillis() + "@gmail.com";
        String donorPhone = testData.uniquePhone();
        Map<String, Object> req = testData.eligibleDonor(donorEmail, donorPhone, "O_POSITIVE");

        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(req)))
                .andExpect(status().isCreated());

        User donorUser = users.findByEmailIgnoreCase(donorEmail).orElseThrow();

        // Assert outbox row exists
        List<EmailOutbox> welcomeRows = outbox.findByUser_IdAndEmailType(donorUser.getId(), EmailType.DONOR_WELCOME);
        assertThat(welcomeRows).isNotEmpty();
        EmailOutbox row = welcomeRows.get(0);
        assertThat(row.getStatus()).isEqualTo(EmailStatus.PENDING);

        // Run worker
        outboxProcessor.process();

        EmailOutbox updated = outbox.findById(row.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(EmailStatus.SENT);
        assertThat(updated.getSentAt()).isNotNull();
    }

    @Test
    @DisplayName("Prompt 5H: Flow 2 (Hospital Registration) queues HOSPITAL_WELCOME")
    public void testHospitalRegistrationQueuesWelcomeEmail() throws Exception {
        String hospEmail = "city.hospital." + System.currentTimeMillis() + "@gmail.com";
        String hospPhone = testData.uniquePhone();
        Map<String, Object> req = testData.hospitalRegistration(hospEmail, hospPhone, "Hosp Reg " + System.currentTimeMillis());

        mvc.perform(post("/api/v1/auth/register/hospital")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(req)))
                .andExpect(status().isCreated());

        User hospUser = users.findByEmailIgnoreCase(hospEmail).orElseThrow();

        List<EmailOutbox> welcomeRows = outbox.findByUser_IdAndEmailType(hospUser.getId(), EmailType.HOSPITAL_WELCOME);
        assertThat(welcomeRows).isNotEmpty();
        EmailOutbox row = welcomeRows.get(0);
        assertThat(row.getStatus()).isEqualTo(EmailStatus.PENDING);

        outboxProcessor.process();

        EmailOutbox updated = outbox.findById(row.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(EmailStatus.SENT);
    }

    @Test
    @DisplayName("Prompt 5H: Flow 3 (Password Reset) queues PASSWORD_RESET_REQUEST and audit trail records outcome")
    public void testPasswordResetAuditAndOutbox() throws Exception {
        String email = "reset.donor." + System.currentTimeMillis() + "@gmail.com";
        String phone = testData.uniquePhone();
        Map<String, Object> req = testData.eligibleDonor(email, phone, "A_POSITIVE");

        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(req)))
                .andExpect(status().isCreated());

        User user = users.findByEmailIgnoreCase(email).orElseThrow();

        mvc.perform(post("/api/v1/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", email))))
                .andExpect(status().isAccepted());

        List<EmailOutbox> resetRows = outbox.findByUser_IdAndEmailType(user.getId(), EmailType.PASSWORD_RESET_REQUEST);
        assertThat(resetRows).isNotEmpty();
        EmailOutbox row = resetRows.get(0);
        assertThat(row.getStatus()).isEqualTo(EmailStatus.PENDING);

        // Audit trail record created
        List<PasswordResetAudit> audits = resetAuditRepo.findAll();
        assertThat(audits).anyMatch(a -> a.getEmail().equalsIgnoreCase(email) && "QUEUED".equals(a.getReasonCode()));

        outboxProcessor.process();

        EmailOutbox updated = outbox.findById(row.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(EmailStatus.SENT);
    }

    @Test
    @DisplayName("Prompt 5H: Flow 3 (Password Reset for non-existent account) creates NO_ACCOUNT audit record")
    public void testPasswordResetNonExistentAccountCreatesAudit() throws Exception {
        String nonExistent = "nonexistent." + System.currentTimeMillis() + "@gmail.com";

        mvc.perform(post("/api/v1/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("email", nonExistent))))
                .andExpect(status().isAccepted());

        List<PasswordResetAudit> audits = resetAuditRepo.findAll();
        assertThat(audits).anyMatch(a -> a.getEmail().equalsIgnoreCase(nonExistent) && "NO_ACCOUNT".equals(a.getReasonCode()));
    }

    @Test
    @DisplayName("Prompt 5H: Flow 4 (Hospital Approval) queues HOSPITAL_APPROVED and worker marks SENT")
    public void testHospitalApprovalQueuesNotification() throws Exception {
        String hospEmail = "approval.hosp." + System.currentTimeMillis() + "@gmail.com";
        String hospPhone = testData.uniquePhone();
        Map<String, Object> req = testData.hospitalRegistration(hospEmail, hospPhone, "Hosp Approval " + System.currentTimeMillis());
        authHelper.registerAndLoginHospital(req);

        Hospital hospital = hospitals.findByRegistrationNo((String) req.get("registrationNo")).orElseThrow();
        Long hospId = hospital.getId();
        String adminToken = createAdminToken();

        mvc.perform(post("/api/v1/admin/hospitals/" + hospId + "/verify")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        User hospUser = users.findByEmailIgnoreCase(hospEmail).orElseThrow();

        List<EmailOutbox> approvalRows = outbox.findByUser_IdAndEmailType(hospUser.getId(), EmailType.HOSPITAL_APPROVED);
        assertThat(approvalRows).isNotEmpty();
        EmailOutbox row = approvalRows.get(0);
        assertThat(row.getStatus()).isEqualTo(EmailStatus.PENDING);

        outboxProcessor.process();

        EmailOutbox updated = outbox.findById(row.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(EmailStatus.SENT);
    }

    @Test
    @DisplayName("Prompt 5H: Flow 4 (Hospital Suspension) queues HOSPITAL_SUSPENDED")
    public void testHospitalSuspensionQueuesNotification() throws Exception {
        String hospEmail = "suspend.hosp." + System.currentTimeMillis() + "@gmail.com";
        String hospPhone = testData.uniquePhone();
        Map<String, Object> req = testData.hospitalRegistration(hospEmail, hospPhone, "Hosp Suspend " + System.currentTimeMillis());
        authHelper.registerAndLoginHospital(req);

        Hospital hospital = hospitals.findByRegistrationNo((String) req.get("registrationNo")).orElseThrow();
        Long hospId = hospital.getId();
        String adminToken = createAdminToken();

        mvc.perform(post("/api/v1/admin/step-up")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("password", "AdminPass123!"))))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/admin/hospitals/" + hospId + "/suspend")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("reason", "Regulatory review required"))))
                .andExpect(status().isOk());

        User hospUser = users.findByEmailIgnoreCase(hospEmail).orElseThrow();

        List<EmailOutbox> suspendedRows = outbox.findByUser_IdAndEmailType(hospUser.getId(), EmailType.HOSPITAL_SUSPENDED);
        assertThat(suspendedRows).isNotEmpty();
        EmailOutbox row = suspendedRows.get(0);
        assertThat(row.getStatus()).isEqualTo(EmailStatus.PENDING);

        outboxProcessor.process();

        EmailOutbox updated = outbox.findById(row.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(EmailStatus.SENT);
    }

}
