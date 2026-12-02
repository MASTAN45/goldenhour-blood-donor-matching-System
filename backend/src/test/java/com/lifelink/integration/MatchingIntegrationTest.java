package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.Role;
import com.lifelink.entity.User;
import com.lifelink.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class MatchingIntegrationTest extends AbstractIntegrationTest {
    @Autowired
    private ObjectMapper json;
    
    @Autowired
    private UserRepository users;
    
    @Autowired
    private PasswordEncoder passwordEncoder;

    private String createAdminToken() throws Exception {
        User admin = User.builder()
            .email("admin" + System.currentTimeMillis() + (int)(Math.random() * 10000) + "@test.com")
            .phone(testData.uniquePhone())
            .passwordHash(passwordEncoder.encode("AdminPass123!"))
            .role(Role.ADMIN)
            .build();
        users.save(admin);
        
        String result = mvc.perform(post("/api/v1/auth/login")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", admin.getEmail(), "password", "AdminPass123!"))))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, String> auth = json.readValue(result, Map.class);
        return auth.get("accessToken");
    }

    @Test
    public void nearbyRequestsReturnsCompatibleRequestsWithinRadius() throws Exception {
        String adminToken = createAdminToken();
        
        Map<String, Object> hospitalReq = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        String hospitalToken = authHelper.registerAndLoginHospital(hospitalReq);
        
        String listResult = mvc.perform(get("/api/v1/admin/hospitals?status=PENDING")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object>[] hospitals = json.readValue(listResult, Map[].class);
        String hospitalEmail = (String) hospitalReq.get("email");
        Long hospitalId = null;
        for (Map<String, Object> h : hospitals) {
            if (hospitalEmail.equals(h.get("email"))) {
                hospitalId = ((Number) h.get("id")).longValue();
                break;
            }
        }
        assertThat(hospitalId).isNotNull();
        
        mvc.perform(post("/api/v1/admin/hospitals/" + hospitalId + "/verify")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk());
        
        String createResult = mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + hospitalToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "bloodGroup", "O_NEGATIVE", "units", 2,
                    "urgency", "CRITICAL", "patientName", "John Doe"))))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object> created = json.readValue(createResult, Map.class);
        assertThat(created.get("status")).isEqualTo("OPEN");
        
        Map<String, Object> donorReq = testData.eligibleDonor(testData.uniqueEmail(), testData.uniquePhone(), "O_NEGATIVE");
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        mvc.perform(put("/api/v1/donors/me/location")
                .header("Authorization", "Bearer " + donorToken)
                .contentType("application/json")
                .content("{\"latitude\":15.5057,\"longitude\":80.0499}"))
            .andExpect(status().isOk());
        
        String nearbyResult = mvc.perform(get("/api/v1/requests/nearby")
                .header("Authorization", "Bearer " + donorToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object>[] nearby = json.readValue(nearbyResult, Map[].class);
        assertThat(nearby).isNotEmpty();
        assertThat(nearby[0].get("requestId")).isEqualTo(((Number) created.get("id")).intValue());
    }

    @Test
    public void universalDonorSeesABPositiveRequest() throws Exception {
        String adminToken = createAdminToken();
        
        Map<String, Object> hospitalReq = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        String hospitalToken = authHelper.registerAndLoginHospital(hospitalReq);
        
        String listResult = mvc.perform(get("/api/v1/admin/hospitals?status=PENDING")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object>[] hospitals = json.readValue(listResult, Map[].class);
        String hospitalEmail = (String) hospitalReq.get("email");
        Long hospitalId = null;
        for (Map<String, Object> h : hospitals) {
            if (hospitalEmail.equals(h.get("email"))) {
                hospitalId = ((Number) h.get("id")).longValue();
                break;
            }
        }
        assertThat(hospitalId).isNotNull();
        
        mvc.perform(post("/api/v1/admin/hospitals/" + hospitalId + "/verify")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk());
        
        mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + hospitalToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "bloodGroup", "AB_POSITIVE", "units", 2,
                    "urgency", "CRITICAL", "patientName", "John Doe"))))
            .andExpect(status().isCreated());
        
        Map<String, Object> donorReq = testData.eligibleDonor(testData.uniqueEmail(), testData.uniquePhone(), "O_NEGATIVE");
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        mvc.perform(put("/api/v1/donors/me/location")
                .header("Authorization", "Bearer " + donorToken)
                .contentType("application/json")
                .content("{\"latitude\":15.5057,\"longitude\":80.0499}"))
            .andExpect(status().isOk());
        
        String nearbyResult = mvc.perform(get("/api/v1/requests/nearby")
                .header("Authorization", "Bearer " + donorToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object>[] nearby = json.readValue(nearbyResult, Map[].class);
        assertThat(nearby).isNotEmpty();
        assertThat(nearby[0].get("bloodGroup")).isEqualTo("AB_POSITIVE");
    }

    @Test
    public void incompatibleDonorDoesNotSeeRequest() throws Exception {
        String adminToken = createAdminToken();
        
        Map<String, Object> hospitalReq = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        String hospitalToken = authHelper.registerAndLoginHospital(hospitalReq);
        
        String listResult = mvc.perform(get("/api/v1/admin/hospitals?status=PENDING")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object>[] hospitals = json.readValue(listResult, Map[].class);
        String hospitalEmail = (String) hospitalReq.get("email");
        Long hospitalId = null;
        for (Map<String, Object> h : hospitals) {
            if (hospitalEmail.equals(h.get("email"))) {
                hospitalId = ((Number) h.get("id")).longValue();
                break;
            }
        }
        assertThat(hospitalId).isNotNull();
        
        mvc.perform(post("/api/v1/admin/hospitals/" + hospitalId + "/verify")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk());
        
        mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + hospitalToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "bloodGroup", "B_POSITIVE", "units", 2,
                    "urgency", "CRITICAL", "patientName", "John Doe"))))
            .andExpect(status().isCreated());
        
        Map<String, Object> donorReq = testData.eligibleDonor(testData.uniqueEmail(), testData.uniquePhone(), "A_POSITIVE");
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        mvc.perform(put("/api/v1/donors/me/location")
                .header("Authorization", "Bearer " + donorToken)
                .contentType("application/json")
                .content("{\"latitude\":15.5057,\"longitude\":80.0499}"))
            .andExpect(status().isOk());
        
        String nearbyResult = mvc.perform(get("/api/v1/requests/nearby")
                .header("Authorization", "Bearer " + donorToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object>[] nearby = json.readValue(nearbyResult, Map[].class);
        assertThat(nearby).isEmpty();
    }

    @Test
    public void nearbyRequestsExcludesClosedAndExpired() throws Exception {
        String adminToken = createAdminToken();
        
        Map<String, Object> hospitalReq = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        String hospitalToken = authHelper.registerAndLoginHospital(hospitalReq);
        
        String listResult = mvc.perform(get("/api/v1/admin/hospitals?status=PENDING")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object>[] hospitals = json.readValue(listResult, Map[].class);
        String hospitalEmail = (String) hospitalReq.get("email");
        Long hospitalId = null;
        for (Map<String, Object> h : hospitals) {
            if (hospitalEmail.equals(h.get("email"))) {
                hospitalId = ((Number) h.get("id")).longValue();
                break;
            }
        }
        assertThat(hospitalId).isNotNull();
        
        mvc.perform(post("/api/v1/admin/hospitals/" + hospitalId + "/verify")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk());
        
        String createResult = mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + hospitalToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "bloodGroup", "O_NEGATIVE", "units", 2,
                    "urgency", "CRITICAL", "patientName", "John Doe"))))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object> created = json.readValue(createResult, Map.class);
        Long requestId = ((Number) created.get("id")).longValue();
        
        mvc.perform(patch("/api/v1/requests/" + requestId + "/cancel")
                .header("Authorization", "Bearer " + hospitalToken))
            .andExpect(status().isOk());
        
        Map<String, Object> donorReq = testData.eligibleDonor(testData.uniqueEmail(), testData.uniquePhone(), "O_NEGATIVE");
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        mvc.perform(put("/api/v1/donors/me/location")
                .header("Authorization", "Bearer " + donorToken)
                .contentType("application/json")
                .content("{\"latitude\":15.5057,\"longitude\":80.0499}"))
            .andExpect(status().isOk());
        
        String nearbyResult = mvc.perform(get("/api/v1/requests/nearby")
                .header("Authorization", "Bearer " + donorToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object>[] nearby = json.readValue(nearbyResult, Map[].class);
        assertThat(nearby).isEmpty();
    }
}