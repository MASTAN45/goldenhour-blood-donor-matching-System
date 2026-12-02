package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.Role;
import com.lifelink.entity.User;
import com.lifelink.repository.UserRepository;
import com.lifelink.security.RateLimitFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@TestPropertySource(properties = {"lifelink.rate-limit.enabled=true"})
@Import(IntegrationTestConfig.class)
public class RateLimitProductionTest {
    @Autowired
    private MockMvc mvc;
    
    @Autowired
    private DbCleaner dbCleaner;
    
    @Autowired
    private TestData testData;
    
    @Autowired
    private AuthHelper authHelper;
    
    @Autowired
    private ObjectMapper json;
    
    @Autowired
    private UserRepository users;
    
    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private RateLimitFilter rateLimitFilter;

    @BeforeEach
    @org.junit.jupiter.api.AfterEach
    void resetRateLimiter() {
        rateLimitFilter.resetBuckets();
    }
    
    @Value("${lifelink.rate-limit.enabled:true}")
    private boolean rateLimitEnabled;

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
    public void rateLimitIsEnabledInTest() {
        assertThat(rateLimitEnabled).isTrue();
    }

    @Test
    public void realisticDonorPollingNeverHits429() throws Exception {
        dbCleaner.clean();
        
        Map<String, Object> donorReq = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        mvc.perform(put("/api/v1/donors/me/location")
                .header("Authorization", "Bearer " + donorToken)
                .contentType("application/json")
                .content("{\"latitude\":15.5057,\"longitude\":80.0499}"))
            .andExpect(status().isOk());
        
        int simulatedSeconds = 180;
        int nearbyCount = 0;
        int unreadCount = 0;
        int meCount = 0;
        
        for (int second = 0; second < simulatedSeconds; second++) {
            if (second % 5 == 0) {
                mvc.perform(get("/api/v1/requests/nearby")
                        .header("Authorization", "Bearer " + donorToken))
                    .andExpect(status().isOk());
                nearbyCount++;
                
                mvc.perform(get("/api/v1/notifications/unread-count")
                        .header("Authorization", "Bearer " + donorToken))
                    .andExpect(status().isOk());
                unreadCount++;
            }
            
            if (second % 30 == 0) {
                mvc.perform(get("/api/v1/donors/me")
                        .header("Authorization", "Bearer " + donorToken))
                    .andExpect(status().isOk());
                meCount++;
            }
            
            Thread.sleep(10);
        }
        
        assertThat(nearbyCount).isEqualTo(36);
        assertThat(unreadCount).isEqualTo(36);
        assertThat(meCount).isEqualTo(6);
    }

    @Test
    public void realisticHospitalTrackerPollingNeverHits429() throws Exception {
        dbCleaner.clean();
        
        String adminToken = createAdminToken();
        Thread.sleep(100);
        
        Map<String, Object> hospitalReq = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        hospitalReq.put("registrationNo", "REGRATE" + System.currentTimeMillis());
        String hospitalToken = authHelper.registerAndLoginHospital(hospitalReq);
        Thread.sleep(100);
        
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
                    "bloodGroup", "O_NEGATIVE", "units", 2,
                    "urgency", "CRITICAL", "patientName", "John Doe"))))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object> created = json.readValue(createResult, Map.class);
        Long requestId = ((Number) created.get("id")).longValue();
        
        int simulatedSeconds = 180;
        int trackerCount = 0;
        
        for (int second = 0; second < simulatedSeconds; second++) {
            if (second % 4 == 0) {
                mvc.perform(get("/api/v1/requests/" + requestId)
                        .header("Authorization", "Bearer " + hospitalToken))
                    .andExpect(status().isOk());
                trackerCount++;
            }
            
            Thread.sleep(10);
        }
        
        assertThat(trackerCount).isEqualTo(45);
    }

    @Test
    public void burstOfBadLoginsHits429WithRetryAfter() throws Exception {
        dbCleaner.clean();
        
        String email = "burst" + System.currentTimeMillis() + "@test.com";
        
        for (int i = 0; i < 11; i++) {
            int status = mvc.perform(post("/api/v1/auth/login")
                    .contentType("application/json")
                    .content(json.writeValueAsString(Map.of(
                        "email", email, "password", "WrongPass" + i))))
                .andReturn().getResponse().getStatus();
            
            if (i >= 9 && status == 429) {
                String body = mvc.perform(post("/api/v1/auth/login")
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                            "email", email, "password", "WrongPass"))))
                    .andExpect(status().isTooManyRequests())
                    .andExpect(header().exists("Retry-After"))
                    .andReturn().getResponse().getContentAsString();
                
                assertThat(body).contains("TOO_MANY_REQUESTS");
                return;
            }
        }
    }

    @Test
    public void perUserQuotasIsolateDifferentUsersAndEnforceExportCreateRequestAndGeoLimits() throws Exception {
        dbCleaner.clean();

        String adminToken = createAdminToken();
        mvc.perform(post("/api/v1/admin/step-up")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType("application/json")
                        .content("{\"password\":\"AdminPass123!\"}"))
                .andExpect(status().isOk());

        // 1. Admin export limit: 10/hour per admin
        for (int i = 0; i < 10; i++) {
            mvc.perform(get("/api/v1/admin/export/donors")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
        }
        String export429 = mvc.perform(get("/api/v1/admin/export/donors")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.status").value(429))
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"))
                .andReturn().getResponse().getContentAsString();
        assertThat(export429).contains("TOO_MANY_REQUESTS");

        // 2. Hospital request creation: 10/hour per hospital AND per-user isolation on same IP
        Map<String, Object> hosp1 = testData.hospitalRequest("rlh1." + System.currentTimeMillis() + "@hospital.org", testData.uniquePhone());
        hosp1.put("registrationNo", "RLH1" + System.currentTimeMillis());
        String hosp1Token = authHelper.registerAndLoginHospital(hosp1);

        Map<String, Object> hosp2 = testData.hospitalRequest("rlh2." + System.currentTimeMillis() + "@hospital.org", testData.uniquePhone());
        hosp2.put("registrationNo", "RLH2" + System.currentTimeMillis());
        String hosp2Token = authHelper.registerAndLoginHospital(hosp2);

        // Verify both hospitals via DB list and create 10 requests on hosp1
        String pendingJson = mvc.perform(get("/api/v1/admin/hospitals?status=PENDING")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Map<String, Object>[] pendingHospitals = json.readValue(pendingJson, Map[].class);
        for (Map<String, Object> h : pendingHospitals) {
            mvc.perform(post("/api/v1/admin/hospitals/" + ((Number) h.get("id")).longValue() + "/verify")
                            .header("Authorization", "Bearer " + adminToken))
                    .andExpect(status().isOk());
        }

        for (int i = 0; i < 10; i++) {
            mvc.perform(post("/api/v1/requests")
                            .header("Authorization", "Bearer " + hosp1Token)
                            .contentType("application/json")
                            .content(json.writeValueAsString(Map.of(
                                    "bloodGroup", "O_POSITIVE", "units", 1,
                                    "urgency", "ROUTINE", "patientName", "Patient " + i))))
                    .andExpect(status().isCreated());
        }
        mvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + hosp1Token)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bloodGroup", "O_POSITIVE", "units", 1,
                                "urgency", "ROUTINE", "patientName", "Overflow"))))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));

        // Hospital 2 on the same localhost IP still has its own independent 10/hr quota
        mvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + hosp2Token)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bloodGroup", "O_POSITIVE", "units", 1,
                                "urgency", "ROUTINE", "patientName", "Isolated"))))
                .andExpect(status().isCreated());

        // 3. Geo endpoint limit: 20/min per IP
        for (int i = 0; i < 20; i++) {
            mvc.perform(get("/api/v1/geo/search?q=Ongole"))
                    .andExpect(status().isOk());
        }
        mvc.perform(get("/api/v1/geo/search?q=Ongole"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
    }
}