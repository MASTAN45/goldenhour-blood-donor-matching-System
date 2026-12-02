package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.Role;
import com.lifelink.entity.User;
import com.lifelink.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class HospitalApprovalIntegrationTest extends AbstractIntegrationTest {
    @Autowired
    private ObjectMapper json;
    
    @Autowired
    private UserRepository users;
    
    @Autowired
    private PasswordEncoder passwordEncoder;

    private String createAdminToken() throws Exception {
        User admin = User.builder()
            .email("admin" + System.currentTimeMillis() + "@test.com")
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
    public void hospitalRegisterStartsPending() throws Exception {
        Map<String, Object> req = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        
        String result = mvc.perform(post("/api/v1/auth/register/hospital")
                .contentType("application/json").content(json.writeValueAsString(req)))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.role").value("REQUESTER"))
            .andReturn().getResponse().getContentAsString();
        
        Map<String, String> auth = json.readValue(result, Map.class);
        String token = auth.get("accessToken");
        
        mvc.perform(get("/api/v1/hospitals/me")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("PENDING"));
    }

    @Test
    public void pendingHospitalCannotCreateRequest() throws Exception {
        Map<String, Object> hospitalReq = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        String hospitalToken = authHelper.registerAndLoginHospital(hospitalReq);
        
        Map<String, Object> requestData = Map.of(
            "bloodGroup", "O_NEGATIVE",
            "units", 2,
            "urgency", "CRITICAL",
            "patientName", "John Doe"
        );
        
        mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + hospitalToken)
                .contentType("application/json")
                .content(json.writeValueAsString(requestData)))
            .andExpect(status().isForbidden());
    }

    @Test
    public void adminCanListPendingHospitals() throws Exception {
        String adminToken = createAdminToken();
        
        Map<String, Object> hospitalReq = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        authHelper.registerAndLoginHospital(hospitalReq);
        
        mvc.perform(get("/api/v1/admin/hospitals?status=PENDING")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].status").value("PENDING"));
    }

    @Test
    public void adminCanVerifyHospital() throws Exception {
        String adminToken = createAdminToken();
        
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
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("VERIFIED"));
        
        mvc.perform(get("/api/v1/hospitals/me")
                .header("Authorization", "Bearer " + hospitalToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("VERIFIED"));
        
        Map<String, Object> requestData = Map.of(
            "bloodGroup", "O_NEGATIVE",
            "units", 2,
            "urgency", "CRITICAL",
            "patientName", "John Doe"
        );
        
        mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + hospitalToken)
                .contentType("application/json")
                .content(json.writeValueAsString(requestData)))
            .andExpect(status().isCreated());
    }

    @Test
    public void adminCanRejectHospitalWithReason() throws Exception {
        String adminToken = createAdminToken();
        
        Map<String, Object> hospitalReq = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        String hospitalToken = authHelper.registerAndLoginHospital(hospitalReq);
        
        String listResult = mvc.perform(get("/api/v1/admin/hospitals?status=PENDING")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object>[] hospitals = json.readValue(listResult, Map[].class);
        Long hospitalId = ((Number) hospitals[0].get("id")).longValue();
        
        mvc.perform(post("/api/v1/admin/hospitals/" + hospitalId + "/reject")
                .header("Authorization", "Bearer " + adminToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("reason", "Invalid registration number"))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("REJECTED"))
            .andExpect(jsonPath("$.rejectionReason").value("Invalid registration number"));
        
        mvc.perform(get("/api/v1/hospitals/me")
                .header("Authorization", "Bearer " + hospitalToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.status").value("REJECTED"))
            .andExpect(jsonPath("$.rejectionReason").value("Invalid registration number"));
    }

    @Test
    public void duplicateRegistrationNumberReturns409() throws Exception {
        String regNo = "REG" + System.currentTimeMillis();
        Map<String, Object> req1 = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        req1.put("registrationNo", regNo);
        
        Map<String, Object> req2 = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        req2.put("registrationNo", regNo);
        
        mvc.perform(post("/api/v1/auth/register/hospital")
                .contentType("application/json").content(json.writeValueAsString(req1)))
            .andExpect(status().isCreated());
        
        mvc.perform(post("/api/v1/auth/register/hospital")
                .contentType("application/json").content(json.writeValueAsString(req2)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("DUPLICATE_ACCOUNT"));
    }

    @Test
    public void duplicateNameAndCityReturns409() throws Exception {
        String name = "City Hospital Alpha";
        String city = "Ongole";
        
        Map<String, Object> req1 = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        req1.put("name", name);
        req1.put("city", city);
        
        Map<String, Object> req2 = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        req2.put("name", name);
        req2.put("city", city);
        
        mvc.perform(post("/api/v1/auth/register/hospital")
                .contentType("application/json").content(json.writeValueAsString(req1)))
            .andExpect(status().isCreated());
        
        mvc.perform(post("/api/v1/auth/register/hospital")
                .contentType("application/json").content(json.writeValueAsString(req2)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value("DUPLICATE_ACCOUNT"));
    }

    @Test
    public void nonAdminCannotAccessAdminEndpoints() throws Exception {
        Map<String, Object> donorReq = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        mvc.perform(get("/api/v1/admin/hospitals")
                .header("Authorization", "Bearer " + donorToken))
            .andExpect(status().isForbidden());
        
        mvc.perform(post("/api/v1/admin/hospitals/1/verify")
                .header("Authorization", "Bearer " + donorToken))
            .andExpect(status().isForbidden());
    }
}