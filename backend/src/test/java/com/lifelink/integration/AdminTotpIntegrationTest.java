package com.lifelink.integration;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.Role;
import com.lifelink.entity.User;
import com.lifelink.repository.UserRepository;
import com.lifelink.security.AdminTotpService;
import com.lifelink.security.JwtService;
import com.lifelink.security.LoginThrottleService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MvcResult;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

public class AdminTotpIntegrationTest extends AbstractIntegrationTest {

    @Autowired private ObjectMapper json;
    @Autowired private UserRepository users;
    @Autowired private PasswordEncoder encoder;
    @Autowired private JwtService jwtService;
    @Autowired private LoginThrottleService throttleService;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private Clock clock;

    private static final String ADMIN_EMAIL = "totp.admin@goldenhour.org";
    private static final String ADMIN_PASS = "AdminStr0ng!2026#";

    @BeforeEach
    void resetThrottle() {
        throttleService.clearAll();
    }

    @Test
    void admin2faLifecycleRequiresStepUpEnforcesTotpLoginPreventsReplayAndConsumesRecoveryCodes() throws Exception {
        // Avoid flaky TOTP boundary rollover mid-test (3 steps used: -1, 0, +1)
        if (Math.floorMod(clock.instant().getEpochSecond(), 30L) >= 27) {
            Thread.sleep(3200L);
        }

        User admin = users.save(User.builder()
                .email(ADMIN_EMAIL)
                .phone("9000000111")
                .passwordHash(encoder.encode(ADMIN_PASS))
                .role(Role.ADMIN)
                .enabled(true)
                .emailVerified(true)
                .build());
        User donor = users.save(User.builder()
                .email("totp.donor@gmail.com")
                .phone("9000000112")
                .passwordHash(encoder.encode(ADMIN_PASS))
                .role(Role.DONOR)
                .enabled(true)
                .emailVerified(true)
                .build());

        String donorToken = jwtService.generateAccessToken(donor);

        // Non-admin & unauthenticated access denied
        mvc.perform(get("/api/v1/admin/2fa/status"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/admin/2fa/setup")
                        .header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isForbidden());

        // Normal password login succeeds when 2FA not yet enrolled
        MvcResult firstLoginRes = mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", ADMIN_EMAIL, "password", ADMIN_PASS))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totpEnabled").value(false))
                .andReturn();
        String adminToken = json.readTree(firstLoginRes.getResponse().getContentAsString()).get("accessToken").asText();

        // Setup requires recent step-up password confirmation
        mvc.perform(post("/api/v1/admin/2fa/setup")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("STEP_UP_REQUIRED"));

        mvc.perform(post("/api/v1/admin/step-up")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("password", ADMIN_PASS))))
                .andExpect(status().isOk());

        MvcResult setupRes = mvc.perform(post("/api/v1/admin/2fa/setup")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.secret").isString())
                .andExpect(jsonPath("$.otpauthUri").isString())
                .andReturn();
        JsonNode setupNode = json.readTree(setupRes.getResponse().getContentAsString());
        String secret = setupNode.get("secret").asText();

        // Secret must be encrypted at rest in DB
        String storedEnc = jdbc.queryForObject(
                "SELECT totp_secret_enc FROM users WHERE id = ?", String.class, admin.getId());
        assertThat(storedEnc).isNotBlank().doesNotContain(secret);

        // Invalid code fails confirmation and does not enable 2FA
        String currentCode = AdminTotpService.generateCodeAt(secret, clock.instant());
        String wrongCode = "000000".equals(currentCode) ? "111111" : "000000";
        mvc.perform(post("/api/v1/admin/2fa/confirm")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("code", wrongCode))))
                .andExpect(status().isBadRequest());

        // Confirm with previous step (-30s) so step 0 remains unused for immediate login verification
        Instant tNow = clock.instant();
        String prevStepCode = AdminTotpService.generateCodeAt(secret, tNow.minusSeconds(30));
        MvcResult confirmRes = mvc.perform(post("/api/v1/admin/2fa/confirm")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("code", prevStepCode))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.recoveryCodes.length()").value(10))
                .andReturn();

        List<String> recoveryCodes = json.convertValue(
                json.readTree(confirmRes.getResponse().getContentAsString()).get("recoveryCodes"),
                json.getTypeFactory().constructCollectionType(List.class, String.class));
        assertThat(recoveryCodes).hasSize(10);

        // Password-only login now demands TOTP_REQUIRED
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", ADMIN_EMAIL, "password", ADMIN_PASS))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("TOTP_REQUIRED"));

        // Wrong TOTP returns 401
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", ADMIN_EMAIL, "password", ADMIN_PASS, "totpCode", wrongCode))))
                .andExpect(status().isUnauthorized());

        // Valid TOTP (step 0) logs in cleanly
        String step0Code = AdminTotpService.generateCodeAt(secret, tNow);
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", ADMIN_EMAIL, "password", ADMIN_PASS, "totpCode", step0Code))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totpEnabled").value(true));

        // Replay of the same TOTP code within the same 30s window is blocked
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", ADMIN_EMAIL, "password", ADMIN_PASS, "totpCode", step0Code))))
                .andExpect(status().isUnauthorized());

        throttleService.clearAll();

        // Single-use recovery code succeeds once and fails on reuse
        String firstRecovery = recoveryCodes.get(0);
        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", ADMIN_EMAIL, "password", ADMIN_PASS, "recoveryCode", firstRecovery))))
                .andExpect(status().isOk());

        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", ADMIN_EMAIL, "password", ADMIN_PASS, "recoveryCode", firstRecovery))))
                .andExpect(status().isUnauthorized());

        // Remaining recovery codes count should now be 9
        mvc.perform(get("/api/v1/admin/2fa/status")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(true))
                .andExpect(jsonPath("$.remainingRecoveryCodes").value(9));

        // Disable 2FA using another single-use recovery code and verify password-only login works again
        mvc.perform(post("/api/v1/admin/2fa/disable")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("recoveryCode", recoveryCodes.get(1)))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.enabled").value(false));

        mvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(Map.of("email", ADMIN_EMAIL, "password", ADMIN_PASS))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totpEnabled").value(false));
    }
}
