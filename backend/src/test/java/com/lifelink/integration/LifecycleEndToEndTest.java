package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.dto.AuthDtos;
import com.lifelink.dto.RequestDtos;
import com.lifelink.entity.*;
import com.lifelink.repository.*;
import com.lifelink.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
public class LifecycleEndToEndTest extends AbstractIntegrationTest {
    @Autowired private ObjectMapper json;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository users;
    @Autowired private DonorProfileRepository donorProfiles;
    @Autowired private HospitalRepository hospitals;
    @Autowired private BloodRequestRepository requests;
    @Autowired private DonorResponseRepository responses;

    @Test
    @Transactional
    void donorProfileEndpointReturnsActiveCommitmentAndCooldown() throws Exception {
        // Create donor with cooldown
        User donor = users.save(User.builder()
                .email("donor@test.com").phone("9876543210")
                .passwordHash("hash").role(Role.DONOR).build());
        DonorProfile profile = donorProfiles.save(DonorProfile.builder()
                .user(donor).fullName("Test Donor").bloodGroup(BloodGroup.O_POSITIVE)
                .gender(Gender.MALE).available(true).locationConsent(true)
                .latitude(15.0).longitude(80.0)
                .dateOfBirth(LocalDate.now().minusYears(25))
                .weightKg(70.0)
                .lastDonationDate(LocalDate.now().minusDays(30))
                .healthDeclarationOk(true).build());
        
        // Create hospital and request
        User hospitalUser = users.save(User.builder()
                .email("hospital@test.com").phone("9999999999")
                .passwordHash("hash").role(Role.REQUESTER).build());
        Hospital hospital = hospitals.save(Hospital.builder()
                .user(hospitalUser).name("Test Hospital").city("Ongole")
                .address("Test Address").state("Andhra Pradesh").country("India")
                .postalCode("523001").phone("9999999999").registrationNo("TEST001")
                .latitude(15.1).longitude(80.1).verified(true).build());
        BloodRequest request = requests.save(BloodRequest.builder()
                .hospital(hospital).requester(hospitalUser)
                .patientNameMasked("P***")
                .bloodGroupNeeded(BloodGroup.O_POSITIVE)
                .component(BloodComponent.WHOLE_BLOOD)
                .unitsNeeded(1).urgency(Urgency.URGENT)
                .latitude(15.1).longitude(80.1)
                .currentRadiusKm(10).lastWaveAt(LocalDateTime.now())
                .reachWithinMinutes(180)
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build());
        
        // Create accepted response
        DonorResponse response = responses.save(DonorResponse.builder()
                .request(request).donor(donor)
                .status(DonorResponseStatus.ACCEPTED)
                .distanceKm(5.0)
                .respondedAt(LocalDateTime.now())
                .build());
        request.setUnitsAccepted(1);
        requests.save(request);
        
        String token = jwtService.generateAccessToken(donor);
        
        MvcResult result = mvc.perform(get("/api/v1/donors/me/profile")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        
        RequestDtos.DonorProfileView view = json.readValue(
                result.getResponse().getContentAsString(),
                RequestDtos.DonorProfileView.class);
        
        assertThat(view.activeCommitment()).isNotNull();
        assertThat(view.activeCommitment().requestId()).isEqualTo(request.getId());
        assertThat(view.activeCommitment().hospitalName()).isEqualTo("Test Hospital");
        
        assertThat(view.cooldown()).isNotNull();
        assertThat(view.cooldown().lastDonationDate()).isEqualTo(LocalDate.now().minusDays(30));
        assertThat(view.cooldown().daysRemaining()).isEqualTo(60); // 90 - 30
    }
    
    @Test
    @Transactional
    void nearbyRequestsShowMatchTypeAndActionableStatus() throws Exception {
        // Create donor
        User donor = users.save(User.builder()
                .email("donor2@test.com").phone("9876543211")
                .passwordHash("hash").role(Role.DONOR).build());
        DonorProfile profile = donorProfiles.save(DonorProfile.builder()
                .user(donor).fullName("Test Donor 2").bloodGroup(BloodGroup.O_NEGATIVE)
                .gender(Gender.MALE).available(true).locationConsent(true)
                .latitude(15.0).longitude(80.0)
                .dateOfBirth(LocalDate.now().minusYears(25))
                .weightKg(70.0)
                .healthDeclarationOk(true).build());
        
        // Create hospital and request for O+ (compatible, not exact)
        User hospitalUser = users.save(User.builder()
                .email("hospital2@test.com").phone("9999999998")
                .passwordHash("hash").role(Role.REQUESTER).build());
        Hospital hospital = hospitals.save(Hospital.builder()
                .user(hospitalUser).name("Test Hospital 2").city("Ongole")
                .address("Test Address 2").state("Andhra Pradesh").country("India")
                .postalCode("523001").phone("9999999998").registrationNo("TEST002")
                .latitude(15.1).longitude(80.1).verified(true).build());
        BloodRequest request = requests.save(BloodRequest.builder()
                .hospital(hospital).requester(hospitalUser)
                .patientNameMasked("P***")
                .bloodGroupNeeded(BloodGroup.O_POSITIVE)
                .component(BloodComponent.WHOLE_BLOOD)
                .unitsNeeded(1).urgency(Urgency.URGENT)
                .latitude(15.1).longitude(80.1)
                .currentRadiusKm(10).lastWaveAt(LocalDateTime.now())
                .reachWithinMinutes(180)
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build());
        
        // Create notified response
        responses.save(DonorResponse.builder()
                .request(request).donor(donor)
                .status(DonorResponseStatus.NOTIFIED)
                .distanceKm(5.0)
                .build());
        
        String token = jwtService.generateAccessToken(donor);
        
        MvcResult result = mvc.perform(get("/api/v1/requests/nearby")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        
        RequestDtos.NearbyView[] views = json.readValue(
                result.getResponse().getContentAsString(),
                RequestDtos.NearbyView[].class);
        
        assertThat(views).hasSize(1);
        assertThat(views[0].matchType()).isEqualTo("COMPATIBLE");
        assertThat(views[0].actionable()).isTrue();
        assertThat(views[0].blockedReason()).isNull();
    }
    
    @Test
    @Transactional
    void nearbyRequestsBlockedWhenDonorInCooldown() throws Exception {
        // Create donor in cooldown
        User donor = users.save(User.builder()
                .email("donor3@test.com").phone("9876543212")
                .passwordHash("hash").role(Role.DONOR).build());
        DonorProfile profile = donorProfiles.save(DonorProfile.builder()
                .user(donor).fullName("Test Donor 3").bloodGroup(BloodGroup.A_POSITIVE)
                .gender(Gender.MALE).available(true).locationConsent(true)
                .latitude(15.0).longitude(80.0)
                .dateOfBirth(LocalDate.now().minusYears(25))
                .weightKg(70.0)
                .lastDonationDate(LocalDate.now().minusDays(30)) // Still in cooldown
                .healthDeclarationOk(true).build());
        
        // Create hospital and request
        User hospitalUser = users.save(User.builder()
                .email("hospital3@test.com").phone("9999999997")
                .passwordHash("hash").role(Role.REQUESTER).build());
        Hospital hospital = hospitals.save(Hospital.builder()
                .user(hospitalUser).name("Test Hospital 3").city("Ongole")
                .address("Test Address 3").state("Andhra Pradesh").country("India")
                .postalCode("523001").phone("9999999997").registrationNo("TEST003")
                .latitude(15.1).longitude(80.1).verified(true).build());
        BloodRequest request = requests.save(BloodRequest.builder()
                .hospital(hospital).requester(hospitalUser)
                .patientNameMasked("P***")
                .bloodGroupNeeded(BloodGroup.A_POSITIVE)
                .component(BloodComponent.WHOLE_BLOOD)
                .unitsNeeded(1).urgency(Urgency.URGENT)
                .latitude(15.1).longitude(80.1)
                .currentRadiusKm(10).lastWaveAt(LocalDateTime.now())
                .reachWithinMinutes(180)
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build());
        
        // Create notified response
        responses.save(DonorResponse.builder()
                .request(request).donor(donor)
                .status(DonorResponseStatus.NOTIFIED)
                .distanceKm(5.0)
                .build());
        
        String token = jwtService.generateAccessToken(donor);
        
        MvcResult result = mvc.perform(get("/api/v1/requests/nearby")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andReturn();
        
        RequestDtos.NearbyView[] views = json.readValue(
                result.getResponse().getContentAsString(),
                RequestDtos.NearbyView[].class);
        
        assertThat(views).hasSize(1);
        assertThat(views[0].matchType()).isEqualTo("EXACT");
        assertThat(views[0].actionable()).isFalse();
        assertThat(views[0].blockedReason()).isEqualTo("DONOR_IN_COOLDOWN");
    }
    
    @Test
    @Transactional
    void withdrawReducesReliabilityAndReleasesSlot() throws Exception {
        // Create donor
        User donor = users.save(User.builder()
                .email("donor4@test.com").phone("9876543213")
                .passwordHash("hash").role(Role.DONOR).build());
        DonorProfile profile = donorProfiles.save(DonorProfile.builder()
                .user(donor).fullName("Test Donor 4").bloodGroup(BloodGroup.B_POSITIVE)
                .gender(Gender.MALE).available(true).locationConsent(true)
                .latitude(15.0).longitude(80.0)
                .dateOfBirth(LocalDate.now().minusYears(25))
                .weightKg(70.0)
                .healthDeclarationOk(true)
                .reliabilityScore(100).build());
        
        // Create hospital and request
        User hospitalUser = users.save(User.builder()
                .email("hospital4@test.com").phone("9999999996")
                .passwordHash("hash").role(Role.REQUESTER).build());
        Hospital hospital = hospitals.save(Hospital.builder()
                .user(hospitalUser).name("Test Hospital 4").city("Ongole")
                .address("Test Address 4").state("Andhra Pradesh").country("India")
                .postalCode("523001").phone("9999999996").registrationNo("TEST004")
                .latitude(15.1).longitude(80.1).verified(true).build());
        BloodRequest request = requests.save(BloodRequest.builder()
                .hospital(hospital).requester(hospitalUser)
                .patientNameMasked("P***")
                .bloodGroupNeeded(BloodGroup.B_POSITIVE)
                .component(BloodComponent.WHOLE_BLOOD)
                .unitsNeeded(1).urgency(Urgency.URGENT)
                .latitude(15.1).longitude(80.1)
                .currentRadiusKm(10).lastWaveAt(LocalDateTime.now())
                .reachWithinMinutes(180)
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build());
        
        // Accept
        responses.save(DonorResponse.builder()
                .request(request).donor(donor)
                .status(DonorResponseStatus.ACCEPTED)
                .distanceKm(5.0)
                .respondedAt(LocalDateTime.now())
                .build());
        request.setUnitsAccepted(1);
        request.setStatus(RequestStatus.FILLED);
        requests.save(request);
        
        String token = jwtService.generateAccessToken(donor);
        
        // Withdraw
        mvc.perform(post("/api/v1/requests/" + request.getId() + "/withdraw")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isNoContent());
        
        // Check reliability reduced
        DonorProfile updated = donorProfiles.findByUser_Id(donor.getId()).orElseThrow();
        assertThat(updated.getReliabilityScore()).isEqualTo(97); // 100 - 3
        
        // Check slot released
        BloodRequest updatedReq = requests.findById(request.getId()).orElseThrow();
        assertThat(updatedReq.getUnitsAccepted()).isEqualTo(0);
        assertThat(updatedReq.getStatus()).isEqualTo(RequestStatus.OPEN);
        
        // Check response status
        DonorResponse response = responses.findByRequest_IdAndDonor_Id(request.getId(), donor.getId()).orElseThrow();
        assertThat(response.getStatus()).isEqualTo(DonorResponseStatus.WITHDRAWN);
    }
}
