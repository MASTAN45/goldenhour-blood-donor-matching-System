package com.lifelink.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.*;
import com.lifelink.integration.AuthHelper;
import com.lifelink.integration.TestData;
import com.lifelink.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Map;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class HospitalNearbyTest {

    @Autowired MockMvc mvc;
    @Autowired HospitalRepository hospitals;
    @Autowired UserRepository users;
    @Autowired DonorProfileRepository donors;
    @Autowired ObjectMapper json;
    @Autowired PasswordEncoder encoder;

    private TestData testData = new TestData();

    @Test
    void donorGets200WithNearbyHospitals() throws Exception {
        // Register and login donor
        AuthHelper auth = new AuthHelper(mvc, json);
        Map<String, Object> donorData = testData.eligibleDonor(testData.uniqueEmail(), testData.uniquePhone(), "O_POSITIVE");
        String token = auth.registerAndLoginDonor(donorData);
        auth.updateLocation(token, 15.5, 80.0);
        
        // Create verified hospital
        User hUser = users.save(User.builder().email("h@test.com").phone("9999999999").passwordHash(encoder.encode("x")).role(Role.REQUESTER).build());
        hospitals.save(Hospital.builder().user(hUser).name("H1").city("Ongole").address("A").latitude(15.51).longitude(80.01).phone("1234567890").registrationNo("REG1").verified(true).build());

        mvc.perform(get("/api/v1/hospitals/nearby?lat=15.5&lng=80.0&radiusKm=10")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].name").value("H1"));
    }

    @Test
    void noTokenReturns401Or403() throws Exception {
        mvc.perform(get("/api/v1/hospitals/nearby?lat=15.5&lng=80.0&radiusKm=10"))
            .andExpect(status().is4xxClientError());
    }

    @Test
    void unverifiedHospitalIsExcluded() throws Exception {
        // Register and login donor
        AuthHelper auth = new AuthHelper(mvc, json);
        Map<String, Object> donorData = testData.eligibleDonor(testData.uniqueEmail(), testData.uniquePhone(), "A_POSITIVE");
        String token = auth.registerAndLoginDonor(donorData);
        auth.updateLocation(token, 15.5, 80.0);
        
        // Create unverified hospital
        User hUser = users.save(User.builder().email("h2@test.com").phone("8888888888").passwordHash(encoder.encode("x")).role(Role.REQUESTER).build());
        hospitals.save(Hospital.builder().user(hUser).name("H2").city("Ongole").address("A").latitude(15.51).longitude(80.01).phone("9999999999").registrationNo("REG2").verified(false).build());

        mvc.perform(get("/api/v1/hospitals/nearby?lat=15.5&lng=80.0&radiusKm=10")
                .header("Authorization", "Bearer " + token))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[?(@.name == 'H2')]").doesNotExist());
    }
}
