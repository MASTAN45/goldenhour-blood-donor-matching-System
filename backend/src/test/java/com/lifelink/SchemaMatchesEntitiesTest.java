package com.lifelink;

import com.lifelink.repository.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Schema validation test: boot against lifelink_test, call findAll on every repository,
 * verify unique keys exist in information_schema.
 */
@SpringBootTest
@ActiveProfiles("test")
public class SchemaMatchesEntitiesTest {

    @Autowired private UserRepository userRepository;
    @Autowired private DonorProfileRepository donorProfileRepository;
    @Autowired private HospitalRepository hospitalRepository;
    @Autowired private BloodRequestRepository bloodRequestRepository;
    @Autowired private DonorResponseRepository donorResponseRepository;
    @Autowired private NotificationLogRepository notificationLogRepository;
    @Autowired private EmailOutboxRepository emailOutboxRepository;
    @Autowired private RefreshTokenRepository refreshTokenRepository;
    @Autowired private PasswordResetTokenRepository passwordResetTokenRepository;
    @Autowired private EmailVerificationTokenRepository emailVerificationTokenRepository;
    @Autowired private AdminRecoveryCodeRepository adminRecoveryCodeRepository;

    @Autowired private JdbcTemplate jdbcTemplate;

    @Test
    void allRepositoriesCanQueryWithoutErrors() {
        // Call findAll with PageRequest.of(0, 1) on every JpaRepository
        // If entity fields map to nonexistent or incompatible DB columns, this will fail
        userRepository.findAll(PageRequest.of(0, 1));
        donorProfileRepository.findAll(PageRequest.of(0, 1));
        hospitalRepository.findAll(PageRequest.of(0, 1));
        bloodRequestRepository.findAll(PageRequest.of(0, 1));
        donorResponseRepository.findAll(PageRequest.of(0, 1));
        notificationLogRepository.findAll(PageRequest.of(0, 1));
        emailOutboxRepository.findAll(PageRequest.of(0, 1));
        refreshTokenRepository.findAll(PageRequest.of(0, 1));
        passwordResetTokenRepository.findAll(PageRequest.of(0, 1));
        emailVerificationTokenRepository.findAll(PageRequest.of(0, 1));
        adminRecoveryCodeRepository.findAll(PageRequest.of(0, 1));
    }

    @Test
    void donorResponsesHasUniqueActiveCommitmentKey() {
        // Verify UNIQUE KEY unique_active_commitment (donor_id, active_flag) exists
        Long count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM information_schema.statistics " +
            "WHERE table_schema = DATABASE() " +
            "AND table_name = 'donor_responses' " +
            "AND index_name = 'unique_active_commitment'",
            Long.class
        );
        assertThat(count).as("unique_active_commitment index must exist").isGreaterThan(0);
    }

    @Test
    void hospitalsHasUniqueNamePerCityKey() {
        // Verify UNIQUE KEY unique_hospital_name_per_city (city, name_normalised) exists
        Long count = jdbcTemplate.queryForObject(
            "SELECT COUNT(*) FROM information_schema.statistics " +
            "WHERE table_schema = DATABASE() " +
            "AND table_name = 'hospitals' " +
            "AND index_name = 'unique_hospital_name_per_city'",
            Long.class
        );
        assertThat(count).as("unique_hospital_name_per_city index must exist").isGreaterThan(0);
    }
}
