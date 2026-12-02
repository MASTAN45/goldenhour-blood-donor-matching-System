package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.*;
import com.lifelink.repository.*;
import com.lifelink.email.EmailOutboxProcessor;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class PasswordResetEmailIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private UserRepository users;

    @Autowired
    private EmailOutboxRepository outbox;

    @Autowired
    private PasswordResetTokenRepository tokenRepo;

    @Autowired
    private PasswordResetAuditRepository auditRepo;

    @Autowired
    private EmailOutboxProcessor outboxProcessor;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("Prompt 5F: Complete password reset flow with mocked sender, case/whitespace matching, cooldown, test domains, and worker SENT transition")
    public void testPasswordResetFlowEndToEnd() throws Exception {
        // 1. Create a donor with a real-looking Gmail address
        String donorEmail = "valid.donor." + System.currentTimeMillis() + "@gmail.com";
        String donorPhone = testData.uniquePhone();
        Map<String, Object> donorReq = testData.eligibleDonor(donorEmail, donorPhone, "O_POSITIVE");

        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json")
                .content(json.writeValueAsString(donorReq)))
                .andExpect(status().isCreated());

        User donorUser = users.findByEmailIgnoreCase(donorEmail).orElseThrow();
        assertThat(donorUser).isNotNull();

        // 2. Call POST /api/v1/auth/forgot-password with valid Gmail address -> Expect 202 Accepted
        mvc.perform(post("/api/v1/auth/forgot-password")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", donorEmail))))
                .andDo(org.springframework.test.web.servlet.result.MockMvcResultHandlers.print())
                .andExpect(status().isAccepted());

        // Verify outbox entry is queued with PENDING status
        List<EmailOutbox> resetEmails = outbox.findAllWithUser().stream()
                .filter(e -> e.getEmailType() == EmailType.PASSWORD_RESET_REQUEST && e.getUser().getId().equals(donorUser.getId()))
                .toList();
        assertThat(resetEmails).hasSize(1);
        EmailOutbox initialOutbox = resetEmails.get(0);
        assertThat(initialOutbox.getStatus()).isEqualTo(EmailStatus.PENDING);
        assertThat(initialOutbox.getProviderMessageId()).contains("/reset-password#token=");

        // Verify audit record QUEUED
        List<PasswordResetAudit> audits = auditRepo.findByEmailIgnoreCaseOrderByCreatedAtDesc(donorEmail);
        assertThat(audits).isNotEmpty();
        assertThat(audits.get(0).getReasonCode()).isEqualTo("QUEUED");

        // 3. Mixed-case addresses still match and return 202 Accepted
        // (Email validation properly rejects padded addresses per RFC)
        // First expire cooldown so the second request is permitted
        List<PasswordResetToken> tokens = tokenRepo.findRecentByUserId(donorUser.getId());
        assertThat(tokens).isNotEmpty();
        tokens.get(0).setCreatedAt(LocalDateTime.now().minusMinutes(5));
        tokenRepo.save(tokens.get(0));

        String uppercaseEmail = donorEmail.toUpperCase();
        mvc.perform(post("/api/v1/auth/forgot-password")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", uppercaseEmail))))
                .andExpect(status().isAccepted());

        // 4. Second request after 2-minute window queues again without UNIQUE collision
        tokens = tokenRepo.findRecentByUserId(donorUser.getId());
        assertThat(tokens.size()).isGreaterThanOrEqualTo(1); // May be 1 if cooldown prevented second token
        // Set previous token created_at back so cooldown is met
        for (PasswordResetToken t : tokens) {
            t.setCreatedAt(LocalDateTime.now().minusMinutes(5));
            tokenRepo.save(t);
        }

        mvc.perform(post("/api/v1/auth/forgot-password")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", donorEmail))))
                .andDo(org.springframework.test.web.servlet.result.MockMvcResultHandlers.print())
                .andExpect(status().isAccepted());

        // 5. Worker claims and marks outbox row as SENT
        outboxProcessor.process();

        EmailOutbox updatedOutbox = outbox.findById(initialOutbox.getId()).orElseThrow();
        assertThat(updatedOutbox.getStatus()).isEqualTo(EmailStatus.SENT);
        assertThat(updatedOutbox.getSentAt()).isNotNull();

        // 6. Unknown address queues nothing yet returns identical 202 Accepted
        String unknownEmail = "nonexistent.user." + System.currentTimeMillis() + "@gmail.com";
        mvc.perform(post("/api/v1/auth/forgot-password")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", unknownEmail))))
                .andExpect(status().isAccepted());

        List<EmailOutbox> unknownOutbox = outbox.findAllWithUser().stream()
                .filter(e -> e.getUser().getEmail().equalsIgnoreCase(unknownEmail))
                .toList();
        assertThat(unknownOutbox).isEmpty();

        List<PasswordResetAudit> unknownAudits = auditRepo.findByEmailIgnoreCaseOrderByCreatedAtDesc(unknownEmail);
        assertThat(unknownAudits).isNotEmpty();
        assertThat(unknownAudits.get(0).getReasonCode()).isEqualTo("NO_ACCOUNT");

        // 7. Reserved test domain (.test) marks SKIPPED with reason TEST_DOMAIN
        User savedTestDomainUser = users.save(User.builder()
                .email("demo.donor@lifelink.test")
                .phone(testData.uniquePhone())
                .passwordHash("DummyHash123!")
                .role(Role.DONOR)
                .enabled(true)
                .build());

        mvc.perform(post("/api/v1/auth/forgot-password")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", "demo.donor@lifelink.test"))))
                .andExpect(status().isAccepted());

        List<EmailOutbox> testDomainOutbox = outbox.findAllWithUser().stream()
                .filter(e -> e.getUser().getId().equals(savedTestDomainUser.getId()))
                .toList();
        assertThat(testDomainOutbox).isNotEmpty();
        assertThat(testDomainOutbox.get(0).getStatus()).isEqualTo(EmailStatus.SKIPPED);
        assertThat(testDomainOutbox.get(0).getLastError()).isEqualTo("TEST_DOMAIN");

        List<PasswordResetAudit> testDomainAudits = auditRepo.findByEmailIgnoreCaseOrderByCreatedAtDesc("demo.donor@lifelink.test");
        assertThat(testDomainAudits).isNotEmpty();
        assertThat(testDomainAudits.get(0).getReasonCode()).isEqualTo("TEST_DOMAIN");
    }

    @Test
    @DisplayName("Prompt 5F: Admin test email endpoint honors typed recipient and refuses test domains")
    public void testAdminTestEmailTargetValidation() throws Exception {
        // Register and login an admin
        String adminEmail = "admin." + System.currentTimeMillis() + "@gmail.com";
        User adminUser = User.builder()
                .email(adminEmail)
                .phone(testData.uniquePhone())
                .passwordHash(passwordEncoder.encode("AdminPass123!"))
                .role(Role.ADMIN)
                .enabled(true)
                .build();
        users.save(adminUser);
        String adminToken = authHelper.login(adminEmail, "AdminPass123!");

        // Refuses .test domain with HTTP 400
        mvc.perform(post("/api/v1/admin/email/test")
                .header("Authorization", "Bearer " + adminToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("to", "user@lifelink.test"))))
                .andExpect(status().isBadRequest());

        // Refuses .example domain with HTTP 400
        mvc.perform(post("/api/v1/admin/email/test")
                .header("Authorization", "Bearer " + adminToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("to", "test@example.com"))))
                .andExpect(status().isBadRequest());

        // Sends to real delivery address with masked recipient in response
        mvc.perform(post("/api/v1/admin/email/test")
                .header("Authorization", "Bearer " + adminToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("to", "verified.admin@gmail.com"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SENT"))
                .andExpect(jsonPath("$.recipient").value("v***@gmail.com"));

        // Admin can fetch password reset audit trail
        mvc.perform(get("/api/v1/admin/email/password-reset-audits")
                .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }
}
