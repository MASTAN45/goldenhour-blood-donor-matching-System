package com.lifelink;

import com.lifelink.entity.*;
import com.lifelink.repository.*;
import com.lifelink.service.AcceptService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Smoke test: insert hospital and donor, create and accept request.
 * Verifies generated columns (name_normalised, active_flag) do not break inserts/updates.
 */
@SpringBootTest
@ActiveProfiles("test")
public class RegistrationAndAcceptSmokeTest {

    @Autowired private AcceptService acceptService;
    @Autowired private HospitalRepository hospitalRepository;
    @Autowired private DonorProfileRepository donorProfileRepository;
    @Autowired private BloodRequestRepository bloodRequestRepository;
    @Autowired private DonorResponseRepository donorResponseRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private jakarta.persistence.EntityManager entityManager;

    @Test
    @Transactional
    void insertHospitalAndDonorCreateRequestAndAccept() {
        // Create hospital user
        User hospitalUser = userRepository.save(User.builder()
                .email("smoketest-hospital@test.com")
                .phone("9876543210")
                .passwordHash(passwordEncoder.encode("Password@123"))
                .role(Role.REQUESTER)
                .build());

        // Create hospital - name_normalised is generated
        Hospital hospital = hospitalRepository.save(Hospital.builder()
                .user(hospitalUser)
                .name("Smoke Test Hospital")
                .type(HospitalType.GOVERNMENT)
                .registrationNo("SMOKE001")
                .address("123 Test Street")
                .city("TestCity")
                .state("TestState")
                .postalCode("500001")
                .latitude(15.5)
                .longitude(80.5)
                .phone("9876543210")
                .verified(true)
                .build());

        // Verify name_normalised was generated (read-only field, may be null on insert until refetch)
        entityManager.flush();
        entityManager.clear(); // Clear persistence context to force re-fetch from DB
        Hospital reloaded = hospitalRepository.findById(hospital.getId()).orElseThrow();
        // Generated column may be computed on insert, just verify it can be read without error
        String normalised = reloaded.getNameNormalised(); // Should not throw

        // Create donor user
        User donorUser = userRepository.save(User.builder()
                .email("smoketest-donor@gmail.com")
                .phone("9876543211")
                .passwordHash(passwordEncoder.encode("Password@123"))
                .role(Role.DONOR)
                .build());

        // Create donor profile
        DonorProfile donor = donorProfileRepository.save(DonorProfile.builder()
                .user(donorUser)
                .fullName("Smoke Test Donor")
                .dateOfBirth(LocalDate.of(1995, 5, 15))
                .gender(Gender.MALE)
                .weightKg(60.0)
                .bloodGroup(BloodGroup.O_POSITIVE)
                .lastDonationDate(LocalDate.of(2024, 8, 1))
                .healthDeclarationOk(true)
                .available(true)
                .latitude(15.51)
                .longitude(80.51)
                .build());

        assertThat(donor.getFullName()).isEqualTo("Smoke Test Donor");

        // Create blood request
        BloodRequest request = bloodRequestRepository.save(BloodRequest.builder()
                .hospital(hospital)
                .requester(hospitalUser)
                .patientNameMasked("P***")
                .bloodGroupNeeded(BloodGroup.O_POSITIVE)
                .component(BloodComponent.WHOLE_BLOOD)
                .unitsNeeded(1)
                .urgency(Urgency.URGENT)
                .latitude(15.5)
                .longitude(80.5)
                .currentRadiusKm(10)
                .lastWaveAt(LocalDateTime.now())
                .reachWithinMinutes(180)
                .expiresAt(LocalDateTime.now().plusHours(24))
                .build());

        assertThat(request.getStatus()).isEqualTo(RequestStatus.OPEN);

        // Create donor response (notified)
        DonorResponse response = donorResponseRepository.save(DonorResponse.builder()
                .request(request)
                .donor(donorUser)
                .status(DonorResponseStatus.NOTIFIED)
                .distanceKm(5.0)
                .build());

        // Accept the request - will trigger active_flag = 1
        acceptService.accept(request.getId(), donorUser.getId());

        // Verify acceptance and active_flag was generated
        DonorResponse accepted = donorResponseRepository.findById(response.getId()).orElseThrow();
        assertThat(accepted.getStatus()).isEqualTo(DonorResponseStatus.ACCEPTED);
        assertThat(((Number) accepted.getActiveFlag()).intValue()).isEqualTo(1); // Generated column for ACCEPTED status
    }
}
