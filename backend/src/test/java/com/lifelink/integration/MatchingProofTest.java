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

public class MatchingProofTest extends AbstractIntegrationTest {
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
    public void eligibleDonorNearHospitalGetsNotifiedWhenCompatibleRequestCreated() throws Exception {
        String adminToken = createAdminToken();
        
        // Create verified hospital at (15.5057, 80.0499)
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
        
        // Create eligible O_NEGATIVE donor at same location
        Map<String, Object> donorReq = testData.eligibleDonor(testData.uniqueEmail(), testData.uniquePhone(), "O_NEGATIVE");
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        mvc.perform(put("/api/v1/donors/me/location")
                .header("Authorization", "Bearer " + donorToken)
                .contentType("application/json")
                .content("{\"latitude\":15.5057,\"longitude\":80.0499}"))
            .andExpect(status().isOk());
        
        // Create O_NEGATIVE request
        mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + hospitalToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "bloodGroup", "O_NEGATIVE", "units", 2,
                    "urgency", "CRITICAL", "patientName", "John Doe"))))
            .andExpect(status().isCreated());
        
        // Verify donor sees the request with myStatus=NOTIFIED
        String nearbyResult = mvc.perform(get("/api/v1/requests/nearby")
                .header("Authorization", "Bearer " + donorToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object>[] nearby = json.readValue(nearbyResult, Map[].class);
        assertThat(nearby).isNotEmpty();
        assertThat(nearby[0].get("myStatus")).isEqualTo("NOTIFIED");
    }
}