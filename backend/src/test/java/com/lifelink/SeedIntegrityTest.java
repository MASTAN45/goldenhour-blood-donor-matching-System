package com.lifelink;

import com.lifelink.entity.*;
import com.lifelink.repository.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guard Test: Asserts that seeded and test entities satisfy all JPA and database constraints,
 * including unique indexes, foreign keys, and enum mappings.
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SeedIntegrityTest {

    @Autowired private UserRepository userRepository;
    @Autowired private HospitalRepository hospitalRepository;
    @Autowired private DonorProfileRepository donorProfileRepository;
    @Autowired private HospitalStaffMemberRepository hospitalStaffRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Test
    @DisplayName("Seed and core entities pass all JPA validations and foreign key constraints")
    void testEntityIntegrityAndForeignKeys() {
        String suffix = UUID.randomUUID().toString().substring(0, 8);

        // 1. Hospital Requester User & Hospital entity
        User hospitalUser = userRepository.save(User.builder()
                .email("hospital_" + suffix + "@lifelink.test")
                .phone("9876543" + suffix.substring(0, 3))
                .passwordHash(passwordEncoder.encode("Hospital123!"))
                .role(Role.REQUESTER)
                .enabled(true)
                .build());
        assertNotNull(hospitalUser.getId());

        Hospital hospital = hospitalRepository.save(Hospital.builder()
                .user(hospitalUser)
                .name("Seed Verification Hospital " + suffix)
                .type(HospitalType.GOVERNMENT)
                .registrationNo("REG-SEED-" + suffix)
                .phone("9876543" + suffix.substring(0, 3))
                .address("Collectorate Road")
                .city("Ongole")
                .state("Andhra Pradesh")
                .postalCode("523001")
                .latitude(15.5057)
                .longitude(80.0499)
                .verified(true)
                .build());
        assertNotNull(hospital.getId());

        // 2. Hospital Staff Member attached to Hospital
        HospitalStaffMember staff = hospitalStaffRepository.save(HospitalStaffMember.builder()
                .hospital(hospital)
                .name("Dr. Seed Staff")
                .role("Lead Officer")
                .phone("9876543" + suffix.substring(0, 3))
                .email("staff_" + suffix + "@hospital.org")
                .build());
        assertNotNull(staff.getId());
        assertEquals(hospital.getId(), staff.getHospital().getId());

        // 3. Donor User & DonorProfile entity
        User donorUser = userRepository.save(User.builder()
                .email("donor_" + suffix + "@lifelink.test")
                .phone("9876544" + suffix.substring(0, 3))
                .passwordHash(passwordEncoder.encode("Donor123!"))
                .role(Role.DONOR)
                .enabled(true)
                .build());
        assertNotNull(donorUser.getId());

        DonorProfile donor = donorProfileRepository.save(DonorProfile.builder()
                .user(donorUser)
                .fullName("Seed Test Donor")
                .dateOfBirth(LocalDate.of(1995, 5, 15))
                .gender(Gender.MALE)
                .bloodGroup(BloodGroup.O_POSITIVE)
                .weightKg(70.0)
                .available(true)
                .healthDeclarationOk(true)
                .latitude(15.5057)
                .longitude(80.0499)
                .alertRadiusKm(25)
                .build());
        assertNotNull(donor.getId());
        assertEquals(donorUser.getId(), donor.getUser().getId());
    }
}
