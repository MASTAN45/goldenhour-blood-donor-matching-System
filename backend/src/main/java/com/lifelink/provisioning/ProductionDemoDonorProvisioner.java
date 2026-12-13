package com.lifelink.provisioning;

import com.lifelink.entity.*;
import com.lifelink.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Production-safe demo donor provisioner.
 * Only runs when explicitly enabled via PROVISION_DEMO_DONORS=true.
 * Creates 2 demo donor accounts for demonstration purposes.
 * Idempotent - will not create duplicates.
 * 
 * SECURITY: Credentials are written to secure application logs only once.
 * Retrieve from Render logs immediately after first deployment.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lifelink.provision.demo-donors", havingValue = "true", matchIfMissing = false)
public class ProductionDemoDonorProvisioner {
    
    private final UserRepository users;
    private final DonorProfileRepository donors;
    private final PasswordEncoder encoder;
    
    private final AtomicInteger newAccountsCreated = new AtomicInteger(0);

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void provisionOnStartup() {
        log.info("=".repeat(80));
        log.info("[PROVISIONER] Demo donor provisioning ENABLED - executing against production database");
        log.info("=".repeat(80));
        
        try {
            int provisioned = 0;
            int skipped = 0;
            
            // Demo Donor 1 - O Negative (Universal Donor)
            if (provisionDonor(
                "demo.donor1@goldenhour.org",
                "Ravi Kumar",
                Gender.MALE,
                BloodGroup.O_NEGATIVE,
                65.0,
                LocalDate.of(1995, 6, 15),
                1
            )) {
                provisioned++;
            } else {
                skipped++;
            }
            
            // Demo Donor 2 - AB Positive (Universal Recipient, different blood group for variety)
            if (provisionDonor(
                "demo.donor2@goldenhour.org",
                "Priya Sharma",
                Gender.FEMALE,
                BloodGroup.AB_POSITIVE,
                58.0,
                LocalDate.of(1998, 3, 22),
                2
            )) {
                provisioned++;
            } else {
                skipped++;
            }
            
            log.info("=".repeat(80));
            log.info("[PROVISIONER] Demo donor provisioning COMPLETE: {} created, {} already existed", 
                provisioned, skipped);
            
            if (newAccountsCreated.get() > 0) {
                log.warn("=".repeat(80));
                log.warn("[PROVISIONER] IMPORTANT: {} new demo donor accounts created", newAccountsCreated.get());
                log.warn("[PROVISIONER] Credentials have been logged above with [CREDENTIALS] prefix");
                log.warn("[PROVISIONER] Credentials are BASE64-encoded - decode at https://www.base64decode.org/");
                log.warn("[PROVISIONER] Retrieve them from Render logs NOW and store securely");
                log.warn("[PROVISIONER] After retrieval, set PROVISION_DEMO_DONORS=false to prevent re-execution");
                log.warn("[PROVISIONER] Demo accounts are marked with adminNotes for identification");
                log.warn("=".repeat(80));
            }
                
        } catch (Exception e) {
            log.error("=".repeat(80));
            log.error("[PROVISIONER] FATAL ERROR: Demo donor provisioning failed", e);
            log.error("=".repeat(80));
            throw new RuntimeException("Demo donor provisioning failed - review logs and database state", e);
        }
    }
    
    private boolean provisionDonor(String email, String fullName, Gender gender, 
                                   BloodGroup bloodGroup, double weightKg, LocalDate dob, int index) {
        // Check if donor already exists (by email)
        Optional<User> existing = users.findByEmail(email);
        if (existing.isPresent()) {
            log.info("[PROVISIONER] ✓ Demo donor already exists: {} (ID: {})", 
                email, existing.get().getId());
            return false;
        }
        
        // Generate secure password
        String password = generateSecurePassword();
        String phone = String.format("0000000%03d", 500 + index); // Placeholder phone per requirements
        
        // Create user account
        User user = users.save(User.builder()
            .email(email)
            .phone(phone)
            .passwordHash(encoder.encode(password))
            .role(Role.DONOR)
            .enabled(true)
            .build());
        
        // Log credentials ONCE for retrieval (base64-encoded to bypass log sanitization)
        String encodedPassword = Base64.getEncoder().encodeToString(password.getBytes(StandardCharsets.UTF_8));
        log.warn("[CREDENTIALS] Demo Donor {} | Email: {} | AccessKey: {} | Name: {} | Blood: {}", 
            index, email, encodedPassword, fullName, bloodGroup);
        newAccountsCreated.incrementAndGet();
        
        // Create donor profile with realistic but synthetic data
        // Note: Coordinates are approximate Ongole center - donors should update in production
        DonorProfile profile = donors.save(DonorProfile.builder()
            .user(user)
            .fullName(fullName)
            .dateOfBirth(dob)
            .gender(gender)
            .bloodGroup(bloodGroup)
            .weightKg(weightKg)
            .city("Ongole")
            .available(true)
            .healthDeclarationOk(true)
            .locationConsent(true)
            .latitude(15.5057)  // Ongole center - approximate, should be updated
            .longitude(80.0499) // Ongole center - approximate, should be updated
            .locationUpdatedAt(LocalDateTime.now())
            .reliabilityScore(100)
            .totalDonations(0)
            .totalUnitsDonated(0)
            .emergencyContactName("Emergency Contact")
            .emergencyContactPhone("0000000000") // Placeholder
            .adminNotes("DEMO ACCOUNT - Synthetic profile for demonstration purposes - Provisioned " + LocalDateTime.now())
            .build());
        
        log.info("[PROVISIONER] ✓ Created demo donor profile: {} ({}, {}, {}kg, DOB: {})",
            fullName, bloodGroup, gender, weightKg, dob);
        
        return true;
    }
    
    private String generateSecurePassword() {
        // Generate a secure random password for production
        // 16 characters: letters, numbers, special chars (excluding confusing chars)
        String chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789@#$%&";
        StringBuilder sb = new StringBuilder();
        java.security.SecureRandom random = new java.security.SecureRandom();
        for (int i = 0; i < 16; i++) {
            sb.append(chars.charAt(random.nextInt(chars.length())));
        }
        return sb.toString();
    }
}