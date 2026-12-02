package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class SecurityIntegrationTest extends AbstractIntegrationTest {
    @Autowired
    private ObjectMapper json;

    @Test
    public void noTokenReturns401OnProtectedEndpoints() throws Exception {
        mvc.perform(get("/api/v1/donors/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/hospitals/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/requests/nearby")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/requests/mine")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/admin/hospitals")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/notifications")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/notifications/unread-count")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/requests")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/requests/1/accept")).andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/donors/me/location")
                .contentType("application/json")
                .content("{\"latitude\":15.5,\"longitude\":80.0}"))
            .andExpect(status().isUnauthorized());
    }

    @Test
    public void donorCannotAccessHospitalEndpoints() throws Exception {
        Map<String, Object> donorReq = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        mvc.perform(get("/api/v1/hospitals/me")
                .header("Authorization", "Bearer " + donorToken))
            .andExpect(status().isForbidden());
        
        mvc.perform(get("/api/v1/requests/mine")
                .header("Authorization", "Bearer " + donorToken))
            .andExpect(status().isForbidden());
        
        mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + donorToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "bloodGroup", "O_NEGATIVE", "units", 2,
                    "urgency", "CRITICAL", "patientName", "John Doe"))))
            .andExpect(status().isForbidden());
    }

    @Test
    public void hospitalCannotAccessDonorEndpoints() throws Exception {
        Map<String, Object> hospitalReq = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        String hospitalToken = authHelper.registerAndLoginHospital(hospitalReq);
        
        mvc.perform(get("/api/v1/donors/me")
                .header("Authorization", "Bearer " + hospitalToken))
            .andExpect(status().isForbidden());
        
        mvc.perform(get("/api/v1/requests/nearby")
                .header("Authorization", "Bearer " + hospitalToken))
            .andExpect(status().isForbidden());
        
        mvc.perform(post("/api/v1/requests/1/accept")
                .header("Authorization", "Bearer " + hospitalToken))
            .andExpect(status().isForbidden());
        
        mvc.perform(put("/api/v1/donors/me/location")
                .header("Authorization", "Bearer " + hospitalToken)
                .contentType("application/json")
                .content("{\"latitude\":15.5,\"longitude\":80.0}"))
            .andExpect(status().isForbidden());
    }

    @Test
    public void nonAdminCannotAccessAdminEndpoints() throws Exception {
        Map<String, Object> donorReq = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        Map<String, Object> hospitalReq = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        String hospitalToken = authHelper.registerAndLoginHospital(hospitalReq);
        
        mvc.perform(get("/api/v1/admin/hospitals")
                .header("Authorization", "Bearer " + donorToken))
            .andExpect(status().isForbidden());
        
        mvc.perform(get("/api/v1/admin/hospitals")
                .header("Authorization", "Bearer " + hospitalToken))
            .andExpect(status().isForbidden());
        
        mvc.perform(get("/api/v1/admin/stats")
                .header("Authorization", "Bearer " + donorToken))
            .andExpect(status().isForbidden());
    }

    @Test
    public void errorBodyShapeFor400ValidationFailed() throws Exception {
        Map<String, Object> req = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        req.put("password", "weak");
        
        String body = mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json")
                .content(json.writeValueAsString(req)))
            .andExpect(status().isBadRequest())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object> error = json.readValue(body, Map.class);
        assertThat(error).containsKeys("timestamp", "status", "code", "message");
        assertThat(error.get("status")).isEqualTo(400);
        assertThat(error.get("code")).isNotNull();
        assertThat(error.get("message")).isNotNull();
    }

    @Test
    public void errorBodyShapeFor401Unauthorized() throws Exception {
        String body = mvc.perform(post("/api/v1/auth/login")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "email", testData.uniqueEmail(),
                    "password", "WrongPass123!"))))
            .andExpect(status().isUnauthorized())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object> error = json.readValue(body, Map.class);
        assertThat(error).containsKeys("timestamp", "status", "message");
        assertThat(error.get("status")).isEqualTo(401);
        assertThat(error.get("message")).isNotNull();
    }

    @Test
    public void errorBodyShapeFor403Forbidden() throws Exception {
        Map<String, Object> donorReq = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        String body = mvc.perform(get("/api/v1/hospitals/me")
                .header("Authorization", "Bearer " + donorToken))
            .andExpect(status().isForbidden())
            .andReturn().getResponse().getContentAsString();
        
        if (body != null && !body.isEmpty()) {
            Map<String, Object> error = json.readValue(body, Map.class);
            assertThat(error).containsKeys("timestamp", "status");
            assertThat(error.get("status")).isEqualTo(403);
        }
    }

    @Test
    public void errorBodyShapeFor404NotFound() throws Exception {
        Map<String, Object> donorReq = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        String body = mvc.perform(patch("/api/v1/notifications/999999/read")
                .header("Authorization", "Bearer " + donorToken))
            .andExpect(status().isNotFound())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object> error = json.readValue(body, Map.class);
        assertThat(error).containsKeys("timestamp", "status");
        assertThat(error.get("status")).isEqualTo(404);
    }

    @Test
    public void errorBodyShapeFor409Conflict() throws Exception {
        String email = testData.uniqueEmail();
        Map<String, Object> req1 = testData.donorRequest(email, testData.uniquePhone());
        Map<String, Object> req2 = testData.donorRequest(email, testData.uniquePhone());
        
        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json")
                .content(json.writeValueAsString(req1)))
            .andExpect(status().isCreated());
        
        String body = mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json")
                .content(json.writeValueAsString(req2)))
            .andExpect(status().isConflict())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object> error = json.readValue(body, Map.class);
        assertThat(error).containsKeys("timestamp", "status", "code", "message");
        assertThat(error.get("status")).isEqualTo(409);
        assertThat(error.get("code")).isEqualTo("DUPLICATE_ACCOUNT");
    }

    @Test
    public void authResponsesNeverContainPasswordHashes() throws Exception {
        Map<String, Object> req = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        
        String registerBody = mvc.perform(post("/api/v1/auth/register/donor")
                .contentType("application/json")
                .content(json.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        
        assertThat(registerBody.toLowerCase()).doesNotContain("password");
        assertThat(registerBody.toLowerCase()).doesNotContain("hash");
        
        String loginBody = mvc.perform(post("/api/v1/auth/login")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "email", req.get("email"),
                    "password", req.get("password")))))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        assertThat(loginBody.toLowerCase()).doesNotContain("password");
        assertThat(loginBody.toLowerCase()).doesNotContain("hash");
    }

    @Test
    public void donorProfileResponsesNeverContainSensitiveData() throws Exception {
        Map<String, Object> donorReq = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        String body = mvc.perform(get("/api/v1/donors/me")
                .header("Authorization", "Bearer " + donorToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        assertThat(body.toLowerCase()).doesNotContain("password");
        assertThat(body.toLowerCase()).doesNotContain("hash");
    }
}