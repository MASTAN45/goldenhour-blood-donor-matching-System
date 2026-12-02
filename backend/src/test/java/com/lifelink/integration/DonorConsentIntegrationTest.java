package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.DonorProfile;
import com.lifelink.entity.User;
import com.lifelink.repository.DonorProfileRepository;
import com.lifelink.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class DonorConsentIntegrationTest extends AbstractIntegrationTest {

    @Autowired private UserRepository users;
    @Autowired private DonorProfileRepository donorProfiles;
    @Autowired private ObjectMapper json;

    @Test
    void recordsVersionedPrivacyHealthAndLocationConsentTimestampsOnRegistration() throws Exception {
        dbCleaner.clean();

        String email = "consent." + System.currentTimeMillis() + "@gmail.com";
        Map<String, Object> body = new LinkedHashMap<>(testData.eligibleDonor(email, testData.uniquePhone(), "O_POSITIVE"));
        body.put("privacyPolicyVersion", "2026-11-v1");
        body.put("privacyConsentAccepted", true);
        body.put("healthConsentAccepted", true);
        body.put("locationConsentAccepted", true);

        mvc.perform(post("/api/v1/auth/register/donor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.accessToken").isNotEmpty());

        User user = users.findByEmail(email).orElseThrow();
        DonorProfile profile = donorProfiles.findByUser_Id(user.getId()).orElseThrow();

        assertThat(profile.getPrivacyPolicyVersion()).isEqualTo("2026-11-v1");
        assertThat(profile.getPrivacyConsentAt()).isNotNull();
        assertThat(profile.getHealthConsentAt()).isNotNull();
        assertThat(profile.getLocationConsentAt()).isNotNull();
        assertThat(profile.isLocationConsent()).isTrue();
    }

    @Test
    void rejectsRegistrationWhenExplicitPrivacyConsentIsFalse() throws Exception {
        dbCleaner.clean();

        String email = "noconsent." + System.currentTimeMillis() + "@gmail.com";
        Map<String, Object> body = new LinkedHashMap<>(testData.eligibleDonor(email, testData.uniquePhone(), "A_POSITIVE"));
        body.put("privacyConsentAccepted", false);

        mvc.perform(post("/api/v1/auth/register/donor")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(json.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.details.privacyConsentAccepted").exists());
    }
}
