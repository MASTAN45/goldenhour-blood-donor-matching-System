package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.Hospital;
import com.lifelink.entity.Role;
import com.lifelink.entity.User;
import com.lifelink.repository.HospitalRepository;
import com.lifelink.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Fuzz & negative validation tests (Control 06) across public and authenticated write endpoints:
 * - SQL injection, XSS payloads, >100 KB oversized bodies (413), malformed JSON (400),
 *   huge out-of-range numbers (400), invalid enums (400), null bytes & Unicode edge cases,
 *   and wrong Content-Type (415). Asserts consistent ApiError format and NEVER HTTP 500.
 */
class InputValidationFuzzIntegrationTest extends AbstractIntegrationTest {

    @Autowired private ObjectMapper json;
    @Autowired private UserRepository users;
    @Autowired private HospitalRepository hospitals;
    @Autowired private PasswordEncoder encoder;

    private String createVerifiedHospitalToken() throws Exception {
        String email = testData.uniqueEmail();
        String token = authHelper.registerAndLoginHospital(testData.hospitalRequest(email, testData.uniquePhone()));
        User u = users.findByEmail(email).orElseThrow();
        Hospital h = hospitals.findFirstByUser_Id(u.getId()).orElseThrow();
        h.setVerified(true);
        hospitals.save(h);
        return token;
    }

    private String createAdminToken() throws Exception {
        String email = "fuzz.admin." + System.currentTimeMillis() + "@goldenhour.org";
        users.save(User.builder()
                .email(email)
                .phone(testData.uniquePhone())
                .passwordHash(encoder.encode("AdminPass!123"))
                .role(Role.ADMIN)
                .enabled(true)
                .build());
        return authHelper.login(email, "AdminPass!123");
    }

    @SuppressWarnings("unchecked")
    private void assertNo500AndApiErrorIf4xx(int status, String body) throws Exception {
        assertThat(status).isLessThan(500);
        if (status >= 400) {
            Map<String, Object> parsed = json.readValue(body, Map.class);
            assertThat(parsed).containsKeys("status", "code", "message");
        }
    }

    @Test
    void enforces100KbBodyLimitAndRejectsWrongMediaTypeAndMalformedJsonWithApiError() throws Exception {
        dbCleaner.clean();
        String donorToken = authHelper.registerAndLoginDonor(testData.eligibleDonor(testData.uniqueEmail(), testData.uniquePhone(), "O_POSITIVE"));
        String hospToken = createVerifiedHospitalToken();

        // 1. > 100 KB body (110 KB) returns 413 PAYLOAD_TOO_LARGE on public and authenticated routes
        String hugeString = "A".repeat(110 * 1024);
        String oversizedBody = "{\"message\":\"" + hugeString + "\"}";

        mvc.perform(post("/api/v1/client-errors")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(oversizedBody))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.status").value(413))
                .andExpect(jsonPath("$.code").value("PAYLOAD_TOO_LARGE"));

        mvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + hospToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bloodGroup\":\"O_POSITIVE\",\"units\":1,\"urgency\":\"CRITICAL\",\"patientName\":\"A\",\"notes\":\"" + hugeString + "\"}"))
                .andExpect(status().isPayloadTooLarge())
                .andExpect(jsonPath("$.code").value("PAYLOAD_TOO_LARGE"));

        // 2. Wrong Content-Type -> 415 UNSUPPORTED_MEDIA_TYPE ApiError
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_XML)
                        .content("<login><email>a@b.com</email></login>"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.status").value(415))
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));

        mvc.perform(put("/api/v1/donors/me/profile")
                        .header("Authorization", "Bearer " + donorToken)
                        .contentType(MediaType.TEXT_PLAIN)
                        .content("fullName=Alice"))
                .andExpect(status().isUnsupportedMediaType())
                .andExpect(jsonPath("$.code").value("UNSUPPORTED_MEDIA_TYPE"));

        // 3. Malformed JSON -> 400 BAD_REQUEST ApiError (never 500)
        List<String> writePaths = List.of("/api/v1/auth/login", "/api/v1/auth/password/forgot", "/api/v1/client-errors");
        for (String p : writePaths) {
            mvc.perform(post(p)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{broken-json"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
        }

        // 4. Huge numbers & invalid enums -> 400 BAD_REQUEST ApiError (never 500)
        mvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + hospToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bloodGroup\":\"O_POSITIVE\",\"units\":999999999,\"urgency\":\"CRITICAL\",\"patientName\":\"Test\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));

        mvc.perform(post("/api/v1/requests")
                        .header("Authorization", "Bearer " + hospToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"bloodGroup\":\"Z_UNKNOWN\",\"units\":1,\"urgency\":\"CRITICAL\",\"patientName\":\"Test\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("BAD_REQUEST"));
    }

    @Test
    void fuzzStringsSqliXssNullBytesAndUnicodeNeverCause500AndSanitizePersistedText() throws Exception {
        dbCleaner.clean();
        String donorToken = authHelper.registerAndLoginDonor(testData.eligibleDonor(testData.uniqueEmail(), testData.uniquePhone(), "O_NEGATIVE"));
        String hospToken = createVerifiedHospitalToken();
        String adminToken = createAdminToken();

        List<String> fuzzPayloads = List.of(
                "' OR '1'='1'; DROP TABLE users;--",
                "<script>alert('xss')</script><img src=x onerror=alert(1)>",
                "Alice\u0000Bob\u0007Control",
                "Unicode\u202EEvil\uD83E\uDE78Test\u0301",
                "=CMD('calc')"
        );

        for (String payload : fuzzPayloads) {
            // Login
            var loginRes = mvc.perform(post("/api/v1/auth/login")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(Map.of("email", payload, "password", payload))))
                    .andReturn().getResponse();
            assertNo500AndApiErrorIf4xx(loginRes.getStatus(), loginRes.getContentAsString());

            // Forgot password
            var forgotRes = mvc.perform(post("/api/v1/auth/password/forgot")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(Map.of("email", payload))))
                    .andReturn().getResponse();
            assertNo500AndApiErrorIf4xx(forgotRes.getStatus(), forgotRes.getContentAsString());

            // Client error report
            var errRes = mvc.perform(post("/api/v1/client-errors")
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(Map.of("message", payload, "route", payload, "component", payload))))
                    .andReturn().getResponse();
            assertNo500AndApiErrorIf4xx(errRes.getStatus(), errRes.getContentAsString());

            // Donor profile update
            var donorProfRes = mvc.perform(put("/api/v1/donors/me/profile")
                            .header("Authorization", "Bearer " + donorToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(Map.of("fullName", payload))))
                    .andReturn().getResponse();
            assertNo500AndApiErrorIf4xx(donorProfRes.getStatus(), donorProfRes.getContentAsString());

            // Donor settings update
            var donorSettingsRes = mvc.perform(put("/api/v1/donors/me/settings")
                            .header("Authorization", "Bearer " + donorToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(Map.of("emergencyContactName", payload, "emergencyContactPhone", "9876543210"))))
                    .andReturn().getResponse();
            assertNo500AndApiErrorIf4xx(donorSettingsRes.getStatus(), donorSettingsRes.getContentAsString());

            // Hospital profile update
            var hospProfRes = mvc.perform(put("/api/v1/hospitals/me/profile")
                            .header("Authorization", "Bearer " + hospToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(Map.of("address", "Road " + payload))))
                    .andReturn().getResponse();
            assertNo500AndApiErrorIf4xx(hospProfRes.getStatus(), hospProfRes.getContentAsString());

            // Blood request notes & patient name
            var reqRes = mvc.perform(post("/api/v1/requests")
                            .header("Authorization", "Bearer " + hospToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(Map.of(
                                    "bloodGroup", "O_NEGATIVE",
                                    "units", 1,
                                    "urgency", "URGENT",
                                    "patientName", "Patient " + payload,
                                    "notes", "Notes " + payload))))
                    .andReturn().getResponse();
            assertNo500AndApiErrorIf4xx(reqRes.getStatus(), reqRes.getContentAsString());

            // Chat endpoint
            var chatRes = mvc.perform(post("/api/v1/chat")
                            .header("Authorization", "Bearer " + donorToken)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(json.writeValueAsString(Map.of("message", payload))))
                    .andReturn().getResponse();
            assertNo500AndApiErrorIf4xx(chatRes.getStatus(), chatRes.getContentAsString());
        }

        // Verify XSS stripped cleanly in saved hospital address & invalid sort/type rejected with 400
        String hospBody = mvc.perform(get("/api/v1/hospitals/me")
                        .header("Authorization", "Bearer " + hospToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        assertThat(hospBody).doesNotContain("<script>");

        mvc.perform(get("/api/v1/admin/hospitals?page=0&size=20&sort=user.passwordHash")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());

        mvc.perform(get("/api/v1/admin/import/users/template")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isBadRequest());

        // Verify CSV export formula injection neutralization when a record begins with '='
        mvc.perform(put("/api/v1/hospitals/me/profile")
                        .header("Authorization", "Bearer " + hospToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("city", "=CMD('calc')"))))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/admin/step-up")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"password\":\"AdminPass!123\"}"))
                .andExpect(status().isOk());

        byte[] csvBytes = mvc.perform(get("/api/v1/admin/export/hospitals")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsByteArray();
        String csv = new String(csvBytes, StandardCharsets.UTF_8);
        assertThat(csv).contains("'=CMD('calc')");
    }
}
