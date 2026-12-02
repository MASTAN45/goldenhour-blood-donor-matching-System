package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.BloodRequest;
import com.lifelink.entity.Role;
import com.lifelink.entity.User;
import com.lifelink.repository.BloodRequestRepository;
import com.lifelink.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class ConcurrentDonorBusyTest extends AbstractIntegrationTest {
    @Autowired
    private ObjectMapper json;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private BloodRequestRepository requests;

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
    void twoConcurrentAcceptsOfDifferentRequestsBySameDonor() throws Exception {
        String adminToken = createAdminToken();
        
        // Create and verify hospital
        Map<String, Object> hospitalReq = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        authHelper.registerAndLoginHospital(hospitalReq);
        
        String listResult = mvc.perform(get("/api/v1/admin/hospitals?status=PENDING")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object>[] hospitals = json.readValue(listResult, Map[].class);
        String hospitalEmail = (String) hospitalReq.get("email");
        Long hospitalUserId = null;
        for (Map<String, Object> h : hospitals) {
            if (hospitalEmail.equals(h.get("email"))) {
                hospitalUserId = ((Number) h.get("userId")).longValue();
                break;
            }
        }
        
        mvc.perform(post("/api/v1/admin/hospitals/" + ((Number)hospitals[0].get("id")).longValue() + "/verify")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk());
        
        User hospital = users.findById(hospitalUserId).orElseThrow();
        String hospitalResult = mvc.perform(post("/api/v1/auth/login")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", hospital.getEmail(), "password", "HospitalPass123!"))))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        Map<String, String> hospitalAuth = json.readValue(hospitalResult, Map.class);
        String hospitalToken = hospitalAuth.get("accessToken");
        
        // Create two requests
        String r1 = mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + hospitalToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "bloodGroup", "O_POSITIVE", "units", 1,
                    "urgency", "CRITICAL", "patientName", "Patient A"))))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        Long req1Id = ((Number) json.readValue(r1, Map.class).get("id")).longValue();
        
        String r2 = mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + hospitalToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "bloodGroup", "O_POSITIVE", "units", 1,
                    "urgency", "URGENT", "patientName", "Patient B"))))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        Long req2Id = ((Number) json.readValue(r2, Map.class).get("id")).longValue();
        
        // Create donor
        Map<String, Object> donorReq = testData.eligibleDonor(testData.uniqueEmail(), testData.uniquePhone(), "O_POSITIVE");
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        mvc.perform(put("/api/v1/donors/me/location")
                .header("Authorization", "Bearer " + donorToken)
                .contentType("application/json")
                .content("{\"latitude\":15.5057,\"longitude\":80.0499}"))
            .andExpect(status().isOk());
        
        Thread.sleep(1000);
        
        // Two threads try to accept different requests concurrently
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        AtomicInteger successCount = new AtomicInteger(0);
        AtomicInteger donorBusyCount = new AtomicInteger(0);
        AtomicInteger otherErrorCount = new AtomicInteger(0);
        
        Thread t1 = new Thread(() -> {
            try {
                ready.countDown();
                start.await();
                // Slight stagger to ensure one completes first
                Thread.sleep(1);
                var result = mvc.perform(post("/api/v1/requests/{id}/accept", req1Id)
                                .header("Authorization", "Bearer " + donorToken))
                        .andReturn();
                int status = result.getResponse().getStatus();
                String body = result.getResponse().getContentAsString();
                if (status == 200) {
                    successCount.incrementAndGet();
                } else if (status == 409 && body.contains("DONOR_BUSY")) {
                    donorBusyCount.incrementAndGet();
                } else {
                    otherErrorCount.incrementAndGet();
                }
            } catch (Exception e) {
                e.printStackTrace();
                otherErrorCount.incrementAndGet();
            }
        });
        
        Thread t2 = new Thread(() -> {
            try {
                ready.countDown();
                start.await();
                Thread.sleep(50); // Ensure t1 finishes first
                var result = mvc.perform(post("/api/v1/requests/{id}/accept", req2Id)
                                .header("Authorization", "Bearer " + donorToken))
                        .andReturn();
                int status = result.getResponse().getStatus();
                String body = result.getResponse().getContentAsString();
                if (status == 200) {
                    successCount.incrementAndGet();
                } else if (status == 409 && body.contains("DONOR_BUSY")) {
                    donorBusyCount.incrementAndGet();
                } else {
                    otherErrorCount.incrementAndGet();
                }
            } catch (Exception e) {
                e.printStackTrace();
                otherErrorCount.incrementAndGet();
            }
        });
        
        t1.start();
        t2.start();
        ready.await();
        start.countDown();
        t1.join();
        t2.join();
        
        assertThat(successCount.get()).isEqualTo(1);
        assertThat(donorBusyCount.get()).isEqualTo(1);
        assertThat(otherErrorCount.get()).isEqualTo(0);
        
        // Verify no slot leaked
        BloodRequest req1After = requests.findById(req1Id).orElseThrow();
        BloodRequest req2After = requests.findById(req2Id).orElseThrow();
        int totalAccepted = req1After.getUnitsAccepted() + req2After.getUnitsAccepted();
        assertThat(totalAccepted).isEqualTo(1);
    }
}
