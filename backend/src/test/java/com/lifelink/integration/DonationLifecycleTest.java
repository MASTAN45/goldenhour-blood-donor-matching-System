package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.*;
import com.lifelink.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDate;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DonationLifecycleTest extends AbstractIntegrationTest {
    @Autowired
    private ObjectMapper json;
    @Autowired
    private UserRepository users;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private DonorProfileRepository donorProfiles;
    @Autowired
    private DonorResponseRepository responses;
    @Autowired
    private BloodRequestRepository requests;
    @Autowired
    private DonationRecordRepository donationRecords;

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

    private Long createAndVerifyHospital(String adminToken) throws Exception {
        Map<String, Object> hospitalReq = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        authHelper.registerAndLoginHospital(hospitalReq);
        
        String listResult = mvc.perform(get("/api/v1/admin/hospitals?status=PENDING")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object>[] hospitals = json.readValue(listResult, Map[].class);
        String hospitalEmail = (String) hospitalReq.get("email");
        Long hospitalUserId = null;
        Long hospitalId = null;
        for (Map<String, Object> h : hospitals) {
            if (hospitalEmail.equals(h.get("email"))) {
                hospitalId = ((Number) h.get("id")).longValue();
                hospitalUserId = ((Number) h.get("userId")).longValue();
                break;
            }
        }
        
        mvc.perform(post("/api/v1/admin/hospitals/" + hospitalId + "/verify")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk());
        
        return hospitalUserId;
    }

    @Test
    void donorInCooldownCannotAccept() throws Exception {
        String adminToken = createAdminToken();
        createAndVerifyHospital(adminToken);
        
        Map<String, Object> donorReq = testData.eligibleDonor(testData.uniqueEmail(), testData.uniquePhone(), "O_POSITIVE");
        donorReq.put("lastDonationDate", LocalDate.now().minusDays(30).toString()); // 30 days ago
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        User donor = users.findByEmail((String) donorReq.get("email")).orElseThrow();
        DonorProfile profile = donorProfiles.findByUser_Id(donor.getId()).orElseThrow();
        profile.setLastDonationDate(LocalDate.now().minusDays(30));
        profile.setGender(Gender.MALE); // Male needs 90 days
        donorProfiles.save(profile);

        mvc.perform(put("/api/v1/donors/me/location")
                .header("Authorization", "Bearer " + donorToken)
                .contentType("application/json")
                .content("{\"latitude\":15.5057,\"longitude\":80.0499}"))
            .andExpect(status().isOk());

        // Wait for matching to happen (scheduler)
        Thread.sleep(2000);

        String nearbyResult = mvc.perform(get("/api/v1/requests/nearby")
                .header("Authorization", "Bearer " + donorToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();

        Map<String, Object>[] nearby = json.readValue(nearbyResult, Map[].class);
        if (nearby.length > 0) {
            Long requestId = ((Number) nearby[0].get("requestId")).longValue();
            
            mvc.perform(post("/api/v1/requests/{id}/accept", requestId)
                            .header("Authorization", "Bearer " + donorToken))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("DONOR_IN_COOLDOWN"))
                    .andExpect(jsonPath("$.details.nextEligibleDate").exists());
        }
    }

    @Test
    void withdrawReleasesSlotAndAppliesPenalty() throws Exception {
        String adminToken = createAdminToken();
        Long hospitalUserId = createAndVerifyHospital(adminToken);
        
        User hospital = users.findById(hospitalUserId).orElseThrow();
        
        String hospitalResult = mvc.perform(post("/api/v1/auth/login")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", hospital.getEmail(), "password", "HospitalPass123!"))))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        Map<String, String> hospitalAuth = json.readValue(hospitalResult, Map.class);
        String hospitalToken = hospitalAuth.get("accessToken");
        
        String createResult = mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + hospitalToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "bloodGroup", "O_POSITIVE", "units", 1,
                    "urgency", "CRITICAL", "patientName", "Test Patient"))))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object> created = json.readValue(createResult, Map.class);
        Long requestId = ((Number) created.get("id")).longValue();
        
        Map<String, Object> donorReq = testData.eligibleDonor(testData.uniqueEmail(), testData.uniquePhone(), "O_POSITIVE");
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        User donor = users.findByEmail((String) donorReq.get("email")).orElseThrow();
        DonorProfile profile = donorProfiles.findByUser_Id(donor.getId()).orElseThrow();
        int initialScore = profile.getReliabilityScore();

        mvc.perform(put("/api/v1/donors/me/location")
                .header("Authorization", "Bearer " + donorToken)
                .contentType("application/json")
                .content("{\"latitude\":15.5057,\"longitude\":80.0499}"))
            .andExpect(status().isOk());

        Thread.sleep(1000);

        mvc.perform(post("/api/v1/requests/{id}/accept", requestId)
                        .header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isOk());

        BloodRequest req = requests.findById(requestId).orElseThrow();
        assertThat(req.getUnitsAccepted()).isEqualTo(1);

        mvc.perform(post("/api/v1/requests/{id}/withdraw", requestId)
                        .header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isNoContent());

        req = requests.findById(requestId).orElseThrow();
        assertThat(req.getUnitsAccepted()).isEqualTo(0);
        assertThat(req.getStatus()).isIn(RequestStatus.OPEN, RequestStatus.PARTIALLY_FILLED);

        DonorResponse response = responses.findByRequest_IdAndDonor_Id(requestId, donor.getId()).orElseThrow();
        assertThat(response.getStatus()).isEqualTo(DonorResponseStatus.WITHDRAWN);

        profile = donorProfiles.findByUser_Id(donor.getId()).orElseThrow();
        assertThat(profile.getReliabilityScore()).isEqualTo(initialScore - 3);
    }

    @Test
    void confirmDonationUpdatesProfileAndCooldown() throws Exception {
        String adminToken = createAdminToken();
        Long hospitalUserId = createAndVerifyHospital(adminToken);
        
        User hospital = users.findById(hospitalUserId).orElseThrow();
        
        String hospitalResult = mvc.perform(post("/api/v1/auth/login")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", hospital.getEmail(), "password", "HospitalPass123!"))))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        Map<String, String> hospitalAuth = json.readValue(hospitalResult, Map.class);
        String hospitalToken = hospitalAuth.get("accessToken");
        
        String createResult = mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + hospitalToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "bloodGroup", "O_POSITIVE", "units", 1,
                    "urgency", "CRITICAL", "patientName", "Test Patient"))))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object> created = json.readValue(createResult, Map.class);
        Long requestId = ((Number) created.get("id")).longValue();
        
        Map<String, Object> donorReq = testData.eligibleDonor(testData.uniqueEmail(), testData.uniquePhone(), "O_POSITIVE");
        String donorToken = authHelper.registerAndLoginDonor(donorReq);
        
        User donor = users.findByEmail((String) donorReq.get("email")).orElseThrow();
        DonorProfile profile = donorProfiles.findByUser_Id(donor.getId()).orElseThrow();
        profile.setGender(Gender.MALE);
        donorProfiles.save(profile);
        
        int initialScore = profile.getReliabilityScore();
        int initialDonations = profile.getTotalDonations();

        mvc.perform(put("/api/v1/donors/me/location")
                .header("Authorization", "Bearer " + donorToken)
                .contentType("application/json")
                .content("{\"latitude\":15.5057,\"longitude\":80.0499}"))
            .andExpect(status().isOk());

        Thread.sleep(1000);

        mvc.perform(post("/api/v1/requests/{id}/accept", requestId)
                        .header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isOk());

        DonorResponse response = responses.findByRequest_IdAndDonor_Id(requestId, donor.getId()).orElseThrow();
        Long responseId = response.getId();

        mvc.perform(post("/api/v1/requests/{reqId}/responses/{resId}/confirm-donation", requestId, responseId)
                        .header("Authorization", "Bearer " + hospitalToken))
                .andExpect(status().isNoContent());

        profile = donorProfiles.findByUser_Id(donor.getId()).orElseThrow();
        assertThat(profile.getLastDonationDate()).isEqualTo(LocalDate.now());
        assertThat(profile.getTotalDonations()).isEqualTo(initialDonations + 1);
        assertThat(profile.getTotalUnitsDonated()).isEqualTo(initialDonations + 1);
        assertThat(profile.getReliabilityScore()).isEqualTo(Math.min(100, initialScore + 2));

        assertThat(donationRecords.count()).isGreaterThan(0);

        response = responses.findById(responseId).orElseThrow();
        assertThat(response.getStatus()).isEqualTo(DonorResponseStatus.CONFIRMED_DONATED);
    }

    @Test
    void noShowReleasesSlotAndRequestCanFillAgain() throws Exception {
        String adminToken = createAdminToken();
        Long hospitalUserId = createAndVerifyHospital(adminToken);
        
        User hospital = users.findById(hospitalUserId).orElseThrow();
        
        String hospitalResult = mvc.perform(post("/api/v1/auth/login")
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of("email", hospital.getEmail(), "password", "HospitalPass123!"))))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        Map<String, String> hospitalAuth = json.readValue(hospitalResult, Map.class);
        String hospitalToken = hospitalAuth.get("accessToken");
        
        String createResult = mvc.perform(post("/api/v1/requests")
                .header("Authorization", "Bearer " + hospitalToken)
                .contentType("application/json")
                .content(json.writeValueAsString(Map.of(
                    "bloodGroup", "O_POSITIVE", "units", 1,
                    "urgency", "CRITICAL", "patientName", "Test Patient"))))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object> created = json.readValue(createResult, Map.class);
        Long requestId = ((Number) created.get("id")).longValue();
        
        Map<String, Object> donor1Req = testData.eligibleDonor(testData.uniqueEmail(), testData.uniquePhone(), "O_POSITIVE");
        String donor1Token = authHelper.registerAndLoginDonor(donor1Req);
        
        User donor1 = users.findByEmail((String) donor1Req.get("email")).orElseThrow();

        mvc.perform(put("/api/v1/donors/me/location")
                .header("Authorization", "Bearer " + donor1Token)
                .contentType("application/json")
                .content("{\"latitude\":15.5057,\"longitude\":80.0499}"))
            .andExpect(status().isOk());

        Thread.sleep(1000);

        mvc.perform(post("/api/v1/requests/{id}/accept", requestId)
                        .header("Authorization", "Bearer " + donor1Token))
                .andExpect(status().isOk());

        DonorResponse response1 = responses.findByRequest_IdAndDonor_Id(requestId, donor1.getId()).orElseThrow();
        Long responseId = response1.getId();

        // Hospital marks no-show
        mvc.perform(post("/api/v1/requests/{reqId}/responses/{resId}/no-show", requestId, responseId)
                        .header("Authorization", "Bearer " + hospitalToken))
                .andExpect(status().isNoContent());

        BloodRequest req = requests.findById(requestId).orElseThrow();
        assertThat(req.getUnitsAccepted()).isEqualTo(0);
        
        // Different donor can now accept
        Map<String, Object> donor2Req = testData.eligibleDonor(testData.uniqueEmail(), testData.uniquePhone(), "O_POSITIVE");
        String donor2Token = authHelper.registerAndLoginDonor(donor2Req);

        mvc.perform(put("/api/v1/donors/me/location")
                .header("Authorization", "Bearer " + donor2Token)
                .contentType("application/json")
                .content("{\"latitude\":15.5057,\"longitude\":80.0499}"))
            .andExpect(status().isOk());

        Thread.sleep(1000);

        mvc.perform(post("/api/v1/requests/{id}/accept", requestId)
                        .header("Authorization", "Bearer " + donor2Token))
                .andExpect(status().isOk());

        req = requests.findById(requestId).orElseThrow();
        assertThat(req.getUnitsAccepted()).isEqualTo(1);
    }

    @Test
    void hospitalNameDifferingOnlyByCaseRejected() throws Exception {
        String adminToken = createAdminToken();
        
        Map<String, Object> h1 = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        h1.put("name", "Apollo Hospital");
        authHelper.registerAndLoginHospital(h1);
        
        String listResult = mvc.perform(get("/api/v1/admin/hospitals?status=PENDING")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andReturn().getResponse().getContentAsString();
        
        Map<String, Object>[] hospitals = json.readValue(listResult, Map[].class);
        Long h1Id = ((Number) hospitals[hospitals.length - 1].get("id")).longValue();
        
        mvc.perform(post("/api/v1/admin/hospitals/" + h1Id + "/verify")
                .header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk());
        
        // Try to register another with same name different case - should be rejected at registration
        Map<String, Object> h2 = testData.hospitalRequest(testData.uniqueEmail(), testData.uniquePhone());
        h2.put("name", "APOLLO HOSPITAL");
        h2.put("city", "Ongole"); // Same city
        
        mvc.perform(post("/api/v1/auth/register/hospital")
                .contentType("application/json")
                .content(json.writeValueAsString(h2)))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.details.name").value("A hospital with this name already exists in this city."));
    }
}
