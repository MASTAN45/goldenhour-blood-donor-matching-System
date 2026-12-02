package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import java.util.Map;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class AuthIntegrationTest extends AbstractIntegrationTest {
    @Autowired
    private ObjectMapper json;

    @Test
    public void registerDonorSuccess() throws Exception {
        Map<String, Object> req = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json").content(json.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.accessToken").exists())
            .andExpect(jsonPath("$.refreshToken").exists())
            .andExpect(jsonPath("$.role").value("DONOR"));
    }

    @Test
    public void duplicateEmailReturns409() throws Exception {
        String email = testData.uniqueEmail();
        Map<String, Object> req1 = testData.donorRequest(email, testData.uniquePhone());
        Map<String, Object> req2 = testData.donorRequest(email, testData.uniquePhone());
        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json").content(json.writeValueAsString(req1)))
            .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json").content(json.writeValueAsString(req2)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("DUPLICATE_ACCOUNT"))
            .andExpect(jsonPath("$.details.email").exists());
    }

    @Test
    public void duplicatePhoneReturns409() throws Exception {
        String phone = testData.uniquePhone();
        Map<String, Object> req1 = testData.donorRequest(testData.uniqueEmail(), phone);
        Map<String, Object> req2 = testData.donorRequest(testData.uniqueEmail(), phone);
        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json").content(json.writeValueAsString(req1)))
            .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json").content(json.writeValueAsString(req2)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("DUPLICATE_ACCOUNT"))
            .andExpect(jsonPath("$.details.phone").exists());
    }

    @Test
    public void gmailDotVariantReturns409() throws Exception {
        String base = "test" + System.currentTimeMillis();
        String email1 = base + "@gmail.com";
        String email2 = base.substring(0, 4) + "." + base.substring(4) + "@gmail.com";
        Map<String, Object> req1 = testData.donorRequest(email1, testData.uniquePhone());
        Map<String, Object> req2 = testData.donorRequest(email2, testData.uniquePhone());
        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json").content(json.writeValueAsString(req1)))
            .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json").content(json.writeValueAsString(req2)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("DUPLICATE_ACCOUNT"));
    }

    @Test
    public void weakPasswordReturns400() throws Exception {
        Map<String, Object> req = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        req.put("password", "weak");
        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json").content(json.writeValueAsString(req)))
            .andExpect(status().isBadRequest());
    }

    @Test
    public void under18Returns400() throws Exception {
        Map<String, Object> req = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        req.put("dateOfBirth", java.time.LocalDate.now().minusYears(17).toString());
        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json").content(json.writeValueAsString(req)))
            .andExpect(status().isBadRequest());
    }

    @Test
    public void loginSuccess() throws Exception {
        Map<String, Object> reg = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json").content(json.writeValueAsString(reg)))
            .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/auth/login")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", reg.get("email"), "password", reg.get("password")))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.accessToken").exists());
    }

    @Test
    public void wrongPasswordReturns401() throws Exception {
        Map<String, Object> reg = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json").content(json.writeValueAsString(reg)))
            .andExpect(status().isCreated());
        mvc.perform(post("/api/v1/auth/login")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", reg.get("email"), "password", "WrongPass123!"))))
            .andExpect(status().isUnauthorized())
            .andExpect(jsonPath("$.message").exists());
    }

    @Test
    public void unknownEmailReturns401WithSameMessage() throws Exception {
        String wrongMsg = mvc.perform(post("/api/v1/auth/login")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", testData.uniqueEmail(), "password", "SomePass123!"))))
            .andExpect(status().isUnauthorized())
            .andReturn().getResponse().getContentAsString();

        Map<String, Object> reg = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json").content(json.writeValueAsString(reg)))
            .andExpect(status().isCreated());

        String wrongPassMsg = mvc.perform(post("/api/v1/auth/login")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", reg.get("email"), "password", "WrongPass123!"))))
            .andExpect(status().isUnauthorized())
            .andReturn().getResponse().getContentAsString();

        Map<String, String> msg1 = json.readValue(wrongMsg, Map.class);
        Map<String, String> msg2 = json.readValue(wrongPassMsg, Map.class);
        assertThat(msg1.get("message")).isEqualTo(msg2.get("message"));
    }
}