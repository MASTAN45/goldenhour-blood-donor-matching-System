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
 * PRODUCT BEHAVIOUR: after donor registration, one DONOR_WELCOME row is queued
 * in email_outbox. The email is sent asynchronously by EmailOutboxProcessor.
 *
 * NOT TESTED HERE (documented in docs/TESTING.md):
 *   - actual sending via EmailOutboxProcessor (requires scheduler tick)
 *   - Brevo provider (requires live API key)
 */
public class WelcomeEmailTest extends AbstractIntegrationTest {

    @Autowired ObjectMapper json;
    @Autowired EmailOutboxRepository emailOutbox;

    @Test
    public void donorRegistration_queuesWelcomeEmail() throws Exception {
        Map<String, Object> req = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());

        mvc.perform(post("/api/v1/auth/register/donor")
                        .contentType("application/json")
                        .content(json.writeValueAsString(req)))
                .andExpect(status().isCreated());

        List<EmailOutbox> pending = emailOutbox.findAllWithUser().stream()
                .filter(e -> e.getEmailType() == EmailType.DONOR_WELCOME)
                .toList();

        assertThat(pending)
                .as("Exactly one DONOR_WELCOME outbox row should be queued after registration")
                .hasSize(1);

        EmailOutbox welcome = pending.get(0);
        assertThat(welcome.getStatus())
                .as("Status must be PENDING (not sent yet — processor runs async)")
                .isEqualTo(EmailStatus.PENDING);
        assertThat(welcome.getUser().getEmail())
                .isEqualTo(((String) req.get("email")).toLowerCase());
    }

    @Test
    public void duplicateDonorRegistration_doesNotQueueWelcomeEmail() throws Exception {
        Map<String, Object> req = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());

        // First registration succeeds
        mvc.perform(post("/api/v1/auth/register/donor")
                        .contentType("application/json")
                        .content(json.writeValueAsString(req)))
                .andExpect(status().isCreated());

        long countAfterFirst = emailOutbox.findAllWithUser().stream()
                .filter(e -> e.getEmailType() == EmailType.DONOR_WELCOME).count();

        // Second registration with same email → 409 Conflict
        mvc.perform(post("/api/v1/auth/register/donor")
                        .contentType("application/json")
                        .content(json.writeValueAsString(req)))
                .andExpect(status().isConflict());

        long countAfterDuplicate = emailOutbox.findAllWithUser().stream()
                .filter(e -> e.getEmailType() == EmailType.DONOR_WELCOME).count();

        assertThat(countAfterDuplicate)
                .as("Duplicate registration must not queue an extra welcome email")
                .isEqualTo(countAfterFirst);
    }
}
