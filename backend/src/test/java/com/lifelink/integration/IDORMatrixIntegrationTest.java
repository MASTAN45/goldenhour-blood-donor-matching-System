package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.*;
import com.lifelink.repository.*;
import com.lifelink.security.AdminStepUpService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class IDORMatrixIntegrationTest extends AbstractIntegrationTest {

    @Autowired private ObjectMapper json;
    @Autowired private UserRepository users;
    @Autowired private HospitalRepository hospitals;
    @Autowired private DonorProfileRepository donorProfiles;
    @Autowired private NotificationLogRepository notifications;
    @Autowired private BloodRequestRepository requests;
    @Autowired private PasswordEncoder passwordEncoder;

    private String registerAndLoginDonor(double lat, double lon) throws Exception {
        Map<String, Object> req = testData.eligibleDonor(testData.uniqueEmail(), testData.uniquePhone(), "O_NEGATIVE");
        String token = authHelper.registerAndLoginDonor(req);
        authHelper.updateLocation(token, lat, lon);
        return token;
    }

    private String createVerifiedHospitalToken(String email) throws Exception {
        Map<String, Object> hospReq = testData.hospitalRequest(email, testData.uniquePhone());
        String token = authHelper.registerAndLoginHospital(hospReq);
        User u = users.findByEmail(email).orElseThrow();
        Hospital h = hospitals.findFirstByUser_Id(u.getId()).orElseThrow();
        h.setVerified(true);
        hospitals.save(h);
        return token;
    }

    private String createAdminToken() throws Exception {
        String email = "admin.matrix." + System.currentTimeMillis() + (int)(Math.random() * 1000) + "@goldenhour.org";
        users.save(User.builder()
                .email(email)
                .phone(testData.uniquePhone())
                .passwordHash(passwordEncoder.encode("AdminPass123!"))
                .role(Role.ADMIN)
                .enabled(true)
                .build());
        return authHelper.login(email, "AdminPass123!");
    }

    @Test
    void idorMatrixEnforcesOwnershipAndRolesAcrossAllIdEndpointsAndAdminStepUp() throws Exception {
        String donorAToken = registerAndLoginDonor(15.5057, 80.0499);
        String donorBToken = registerAndLoginDonor(15.5058, 80.0498);

        String hospAEmail = testData.uniqueEmail();
        String hospAToken = createVerifiedHospitalToken(hospAEmail);
        String hospBToken = createVerifiedHospitalToken(testData.uniqueEmail());
        String adminToken = createAdminToken();

        User donorAUser = users.findAll().stream().filter(u -> u.getRole() == Role.DONOR).findFirst().orElseThrow();
        DonorProfile donorAProfile = donorProfiles.findByUser_Id(donorAUser.getId()).orElseThrow();
        User hospAUser = users.findByEmail(hospAEmail).orElseThrow();
        Hospital hospA = hospitals.findFirstByUser_Id(hospAUser.getId()).orElseThrow();

        // 1. Hospital staff resource ownership (Hosp A creates, Hosp B blocked, Donor blocked, No token 401)
        String staffBody = mvc.perform(post("/api/v1/hospitals/me/staff")
                        .header("Authorization", "Bearer " + hospAToken)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("name", "Nurse Asha", "role", "Coordinator", "phone", "9876543210"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long staffId = ((Number) json.readValue(staffBody, Map.class).get("id")).longValue();

        mvc.perform(put("/api/v1/hospitals/me/staff/" + staffId)
                        .contentType("application/json")
                        .content("{\"name\":\"X\",\"role\":\"Y\",\"phone\":\"9876543210\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(put("/api/v1/hospitals/me/staff/" + staffId)
                        .header("Authorization", "Bearer " + donorAToken)
                        .contentType("application/json")
                        .content("{\"name\":\"X\",\"role\":\"Y\",\"phone\":\"9876543210\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(put("/api/v1/hospitals/me/staff/" + staffId)
                        .header("Authorization", "Bearer " + hospBToken)
                        .contentType("application/json")
                        .content("{\"name\":\"Hacked\",\"role\":\"Admin\",\"phone\":\"9876543210\"}"))
                .andExpect(status().is4xxClientError()); // 403 or 404 (cannot modify Hosp A staff)
        mvc.perform(delete("/api/v1/hospitals/me/staff/" + staffId)
                        .header("Authorization", "Bearer " + hospBToken))
                .andExpect(status().is4xxClientError());

        // 2. Notification IDOR (Notification belongs to Donor A; Donor B / Hosp / No token rejected)
        NotificationLog notif = notifications.save(NotificationLog.builder()
                .userId(donorAUser.getId())
                .channel(NotificationChannel.WEBSOCKET)
                .title("Urgent alert")
                .message("Blood needed")
                .readFlag(false)
                .build());

        mvc.perform(patch("/api/v1/notifications/" + notif.getId() + "/read"))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch("/api/v1/notifications/" + notif.getId() + "/read")
                        .header("Authorization", "Bearer " + donorBToken))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/v1/notifications/" + notif.getId() + "/read")
                        .header("Authorization", "Bearer " + hospAToken))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/v1/notifications/" + notif.getId() + "/read")
                        .header("Authorization", "Bearer " + donorAToken))
                .andExpect(status().isNoContent());

        // 3. Blood Request IDOR (Hosp A creates -> Donor A accepts -> cross-tenant checks)
        String createReq = mvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + hospAToken)
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of(
                                "bloodGroup", "O_NEGATIVE", "units", 1,
                                "urgency", "CRITICAL", "patientName", "Patient One"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        long reqId = ((Number) json.readValue(createReq, Map.class).get("id")).longValue();

        mvc.perform(get("/api/v1/requests/" + reqId)).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/requests/" + reqId).header("Authorization", "Bearer " + hospBToken))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/requests/" + reqId).header("Authorization", "Bearer " + donorAToken))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/v1/requests/" + reqId + "/cancel").header("Authorization", "Bearer " + hospBToken))
                .andExpect(status().isForbidden());

        // Donor B cannot read contact of a request Donor B didn't accept; Donor A accepts -> gets contact
        mvc.perform(post("/api/v1/requests/" + reqId + "/accept").header("Authorization", "Bearer " + donorAToken))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/requests/" + reqId + "/contact").header("Authorization", "Bearer " + donorBToken))
                .andExpect(status().is4xxClientError()); // 403/404

        String trackerBody = mvc.perform(get("/api/v1/requests/" + reqId).header("Authorization", "Bearer " + hospAToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> responses = (List<Map<String, Object>>) json.readValue(trackerBody, Map.class).get("responses");
        long responseId = ((Number) responses.get(0).get("responseId")).longValue();

        mvc.perform(post("/api/v1/requests/" + reqId + "/responses/" + responseId + "/confirm-donation")
                        .header("Authorization", "Bearer " + hospBToken))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/requests/" + reqId + "/responses/" + responseId + "/confirm-donation")
                        .header("Authorization", "Bearer " + donorAToken))
                .andExpect(status().isForbidden());

        // 4. Profile & Settings cross-role checks
        mvc.perform(get("/api/v1/donors/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/donors/me").header("Authorization", "Bearer " + hospAToken)).andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/hospitals/me/settings").header("Authorization", "Bearer " + donorAToken)).andExpect(status().isForbidden());

        // 5. Admin routes: 401 without token, 403 for DONOR and REQUESTER
        List<String> adminGetPaths = List.of(
                "/api/v1/admin/hospitals",
                "/api/v1/admin/donors",
                "/api/v1/admin/donors/" + donorAProfile.getId(),
                "/api/v1/admin/requests",
                "/api/v1/admin/audit",
                "/api/v1/admin/export/donors",
                "/api/v1/admin/email/outbox",
                "/api/v1/admin/chat/health",
                "/api/v1/admin/import/jobs"
        );
        for (String path : adminGetPaths) {
            mvc.perform(get(path)).andExpect(status().isUnauthorized());
            mvc.perform(get(path).header("Authorization", "Bearer " + donorAToken)).andExpect(status().isForbidden());
            mvc.perform(get(path).header("Authorization", "Bearer " + hospAToken)).andExpect(status().isForbidden());
        }

        // 6. Admin Step-Up check: PII reveal, suspend, export return 403 before password confirmation
        mvc.perform(post("/api/v1/admin/donors/" + donorAProfile.getId() + "/reveal")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType("application/json")
                        .content("{\"reason\":\"EMERGENCY_DISPATCH\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("STEP_UP_REQUIRED")));

        mvc.perform(get("/api/v1/admin/export/donors")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());

        // Wrong password rejected with 401
        mvc.perform(post("/api/v1/admin/step-up")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType("application/json")
                        .content("{\"password\":\"WrongPassword123!\"}"))
                .andExpect(status().isUnauthorized());

        // Valid password unlocks step-up sensitive endpoints
        mvc.perform(post("/api/v1/admin/step-up")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType("application/json")
                        .content("{\"password\":\"AdminPass123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.verified").value(true));

        mvc.perform(post("/api/v1/admin/donors/" + donorAProfile.getId() + "/reveal")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType("application/json")
                        .content("{\"reason\":\"EMERGENCY_DISPATCH\"}"))
                .andExpect(status().isOk());

        mvc.perform(get("/api/v1/admin/export/donors")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/admin/hospitals/" + hospA.getId() + "/suspend")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType("application/json")
                        .content("{\"reason\":\"Audit test\"}"))
                .andExpect(status().isOk());
    }
}
