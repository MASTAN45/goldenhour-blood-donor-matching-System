package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.Role;
import com.lifelink.entity.User;
import com.lifelink.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.Arrays;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class IDORSecurityTest extends AbstractIntegrationTest {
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
    public void hospitalBCannotReadHospitalARequest() throws Exception {
        String adminToken = createAdminToken();
        
        Map<String, Object> hospitalA = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        String hospitalAToken = authHelper.registerAndLoginHospital(hospitalA);
        
        Map<String, Object> hospitalB = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        String hospitalBToken = authHelper.registerAndLoginHospital(hospitalB);
        
        String listA = mvc.perform(get("/api/v1/admin/hospitals?status=PENDING")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object>[] hospitalsA = json.readValue(listA, Map[].class);
        String hospitalAEmail = (String) hospitalA.get("email");
        Long hospitalAId = Arrays.stream(hospitalsA)
            .filter(h -> hospitalAEmail.equals(h.get("email")))
            .map(h -> ((Number) h.get("id")).longValue())
            .findFirst()
            .orElseThrow(() -> new AssertionError("Hospital A not found in PENDING list"));
        
        mvc.perform(post("/api/v1/admin/hospitals/" + hospitalAId + "/verify")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk());
        
        String createResult = mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + hospitalAToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "bloodGroup", "O_NEGATIVE", "units", 2,
                    "urgency", "CRITICAL", "patientName", "John Doe"))))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object> created = json.readValue(createResult, Map.class);
        Long requestId = ((Number) created.get("id")).longValue();
        
        mvc.perform(get("/api/v1/requests/" + requestId)
                .header("Authorization", "Bearer " + hospitalBToken))
            .andExpect(status().isForbidden());
    }

    @Test
    public void hospitalBCannotCancelHospitalARequest() throws Exception {
        String adminToken = createAdminToken();
        
        Map<String, Object> hospitalA = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        String hospitalAToken = authHelper.registerAndLoginHospital(hospitalA);
        
        Map<String, Object> hospitalB = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        String hospitalBToken = authHelper.registerAndLoginHospital(hospitalB);
        
        String listA = mvc.perform(get("/api/v1/admin/hospitals?status=PENDING")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object>[] hospitalsA = json.readValue(listA, Map[].class);
        String hospitalAEmail = (String) hospitalA.get("email");
        Long hospitalAId = Arrays.stream(hospitalsA)
            .filter(h -> hospitalAEmail.equals(h.get("email")))
            .map(h -> ((Number) h.get("id")).longValue())
            .findFirst()
            .orElseThrow(() -> new AssertionError("Hospital A not found in PENDING list"));
        
        mvc.perform(post("/api/v1/admin/hospitals/" + hospitalAId + "/verify")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk());
        
        String createResult = mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + hospitalAToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "bloodGroup", "O_NEGATIVE", "units", 2,
                    "urgency", "CRITICAL", "patientName", "John Doe"))))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object> created = json.readValue(createResult, Map.class);
        Long requestId = ((Number) created.get("id")).longValue();
        
        mvc.perform(patch("/api/v1/requests/" + requestId + "/cancel")
                .header("Authorization", "Bearer " + hospitalBToken))
            .andExpect(status().isForbidden());
    }

    @Test
    public void donorACannotMarkDonorBNotificationAsRead() throws Exception {
        Map<String, Object> donorA = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        String donorAToken = authHelper.registerAndLoginDonor(donorA);
        
        Map<String, Object> donorB = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        String donorBToken = authHelper.registerAndLoginDonor(donorB);
        
        mvc.perform(patch("/api/v1/notifications/1/read")
                .header("Authorization", "Bearer " + donorAToken))
            .andExpect(status().isNotFound());
    }

    @Test
    public void donorCannotAcceptRequestNotNotifiedAbout() throws Exception {
        String adminToken = createAdminToken();
        
        Map<String, Object> donorReq = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        Map<String, Object> hospitalReq = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        String hospitalToken = authHelper.registerAndLoginHospital(hospitalReq);
        
        String listResult = mvc.perform(get("/api/v1/admin/hospitals?status=PENDING")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object>[] hospitals = json.readValue(listResult, Map[].class);
        Long hospitalId = ((Number) hospitals[0].get("id")).longValue();
        
        mvc.perform(post("/api/v1/admin/hospitals/" + hospitalId + "/verify")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk());
        
        String createResult = mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + hospitalToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "bloodGroup", "A_POSITIVE", "units", 2,
                    "urgency", "CRITICAL", "patientName", "John Doe"))))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object> created = json.readValue(createResult, Map.class);
        Long requestId = ((Number) created.get("id")).longValue();
        
        mvc.perform(post("/api/v1/requests/" + requestId + "/accept")
                .header("Authorization", "Bearer " + donorToken))
            .andExpect(status().isForbidden());
    }

    @Test
    public void donorCannotFetchContactForRequestNotAccepted() throws Exception {
        String adminToken = createAdminToken();
        
        Map<String, Object> donorReq = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        Map<String, Object> hospitalReq = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        String hospitalToken = authHelper.registerAndLoginHospital(hospitalReq);
        
        String listResult = mvc.perform(get("/api/v1/admin/hospitals?status=PENDING")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object>[] hospitals = json.readValue(listResult, Map[].class);
        Long hospitalId = ((Number) hospitals[0].get("id")).longValue();
        
        mvc.perform(post("/api/v1/admin/hospitals/" + hospitalId + "/verify")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk());
        
        String createResult = mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + hospitalToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "bloodGroup", "A_POSITIVE", "units", 2,
                    "urgency", "CRITICAL", "patientName", "John Doe"))))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object> created = json.readValue(createResult, Map.class);
        Long requestId = ((Number) created.get("id")).longValue();
        
        mvc.perform(get("/api/v1/requests/" + requestId + "/contact")
                .header("Authorization", "Bearer " + donorToken))
            .andExpect(status().isForbidden());
    }
}