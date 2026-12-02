package com.lifelink.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.Role;
import com.lifelink.entity.User;
import com.lifelink.integration.AbstractIntegrationTest;
import com.lifelink.repository.UserRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class StrictDeserializationTest extends AbstractIntegrationTest {

    @Autowired
    private ObjectMapper json;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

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
    @DisplayName("Prompt 5H: Unknown property in forgot-password request fails with HTTP 400")
    public void testUnknownPropertyInForgotPasswordFailsWith400() throws Exception {
        Map<String, Object> payload = Map.of(
                "email", "donor@gmail.com",
                "unexpectedField", "malicious_or_typoed_payload"
        );

        mvc.perform(post("/api/v1/auth/forgot-password")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(payload)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Prompt 5H: Unknown property in admin test email fails with HTTP 400")
    public void testUnknownPropertyInAdminTestEmailFailsWith400() throws Exception {
        String adminToken = createAdminToken();

        Map<String, Object> payload = Map.of(
                "to", "donor@gmail.com",
                "unrecognizedKey", "value"
        );

        mvc.perform(post("/api/v1/admin/email/test")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(payload)))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Prompt 5H: Unknown property in reset-password request fails with HTTP 400")
    public void testUnknownPropertyInResetPasswordFailsWith400() throws Exception {
        Map<String, Object> payload = Map.of(
                "token", "valid-token-string",
                "newPassword", "ValidPassword@123",
                "extraField", "invalid"
        );

        mvc.perform(post("/api/v1/auth/password/reset")
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(payload)))
                .andExpect(status().isBadRequest());
    }
}
