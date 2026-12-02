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
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class AdminTestEmailValidationTest extends AbstractIntegrationTest {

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
    @DisplayName("Prompt 5H: Admin test email with blank recipient returns HTTP 400")
    public void testBlankRecipientReturns400() throws Exception {
        String adminToken = createAdminToken();

        mvc.perform(post("/api/v1/admin/email/test")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("to", "   "))))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Prompt 5H: Admin test email with empty body and no TEST_EMAIL_TO returns HTTP 400")
    public void testEmptyBodyReturns400() throws Exception {
        String adminToken = createAdminToken();

        mvc.perform(post("/api/v1/admin/email/test")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("Prompt 5H: Admin test email strictly refuses reserved test domains (.test, .example, .invalid, .localhost)")
    public void testRefusesReservedTestDomains() throws Exception {
        String adminToken = createAdminToken();

        String[] testDomains = {
                "admin@lifelink.test",
                "user@hospital.example",
                "test@donor.invalid",
                "local@mail.localhost"
        };

        for (String email : testDomains) {
            mvc.perform(post("/api/v1/admin/email/test")
                    .header("Authorization", "Bearer " + adminToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(json.writeValueAsString(Map.of("to", email))))
                    .andExpect(status().isBadRequest());
        }
    }

    @Test
    @DisplayName("Prompt 5H: Valid typed Gmail delivers without fallback to admin email")
    public void testValidRecipientDeliversWithoutFallback() throws Exception {
        String adminToken = createAdminToken();
        String realEmail = "shaikmastanvali2308@gmail.com";

        mvc.perform(post("/api/v1/admin/email/test")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("to", realEmail))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SENT"))
                .andExpect(jsonPath("$.recipient").value("s***@gmail.com"))
                .andExpect(jsonPath("$.provider").isNotEmpty());
    }

    @Test
    @DisplayName("Prompt 5H: Alias fields (recipient, email, toEmail) are supported")
    public void testAliasesSupported() throws Exception {
        String adminToken = createAdminToken();
        String realEmail = "doctor.smith@cityhospital.org";

        mvc.perform(post("/api/v1/admin/email/test")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(json.writeValueAsString(Map.of("recipient", realEmail))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("SENT"))
                .andExpect(jsonPath("$.recipient").value("d***@cityhospital.org"));
    }
}
