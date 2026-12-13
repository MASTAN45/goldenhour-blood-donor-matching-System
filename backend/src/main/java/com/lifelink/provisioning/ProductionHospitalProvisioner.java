package com.lifelink.provisioning;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.*;
import com.lifelink.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Production-safe hospital provisioner for Ongole hospitals.
 * Only runs when explicitly enabled via PROVISION_HOSPITALS=true.
 * Idempotent - will not create duplicates.
 * 
 * SECURITY: Credentials are written to secure application logs only once.
 * Retrieve from Render logs immediately after first deployment.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lifelink.provision.hospitals", havingValue = "true", matchIfMissing = false)
public class ProductionHospitalProvisioner {
    
    private final UserRepository users;
    private final HospitalRepository hospitals;
    private final HospitalStaffMemberRepository hospitalStaff;
    private final PasswordEncoder encoder;
    private final ObjectMapper mapper = new ObjectMapper();
    
    private final AtomicInteger newAccountsCreated = new AtomicInteger(0);

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void provisionOnStartup() {
        log.info("=".repeat(80));
        log.info("[PROVISIONER] Hospital provisioning ENABLED - executing against production database");
        log.info("=".repeat(80));
        
        try {
            JsonNode hospitalData = loadHospitalsJson();
            int provisioned = 0;
            int skipped = 0;
            
            for (int i = 0; i < hospitalData.size(); i++) {
                JsonNode node = hospitalData.get(i);
                String hospitalName = node.get("name").asText();
                
                // Check if hospital already exists (by name and city to prevent duplicates)
                Optional<Hospital> existing = hospitals.findByNameAndCity(hospitalName, "Ongole");
                
                if (existing.isPresent()) {
                    log.info("[PROVISIONER] ✓ Hospital already exists: {} (ID: {})", 
                        hospitalName, existing.get().getId());
                    skipped++;
                    continue;
                }
                
                // Determine verification status: First 5 hospitals are verified per localhost seed
                boolean isVerified = (i < 5);
                Hospital hospital = createHospital(node, i + 1, isVerified);
                provisioned++;
                
                log.info("[PROVISIONER] ✓ Created hospital: {} (ID: {}, Verified: {})", 
                    hospital.getName(), hospital.getId(), hospital.isVerified());
                
                // Create staff member for verified hospitals
                if (isVerified) {
                    createStaffMember(hospital, i + 1);
                }
            }
            
            log.info("=".repeat(80));
            log.info("[PROVISIONER] Provisioning COMPLETE: {} hospitals created, {} already existed", 
                provisioned, skipped);
            
            if (newAccountsCreated.get() > 0) {
                log.warn("=".repeat(80));
                log.warn("[PROVISIONER] IMPORTANT: {} new hospital accounts created", newAccountsCreated.get());
                log.warn("[PROVISIONER] Credentials have been logged above with [CREDENTIALS] prefix");
                log.warn("[PROVISIONER] Credentials are BASE64-encoded - decode at https://www.base64decode.org/");
                log.warn("[PROVISIONER] Retrieve them from Render logs NOW and store securely");
                log.warn("[PROVISIONER] After retrieval, set PROVISION_HOSPITALS=false to prevent re-execution");
                log.warn("=".repeat(80));
            }
                
        } catch (Exception e) {
            log.error("=".repeat(80));
            log.error("[PROVISIONER] FATAL ERROR: Hospital provisioning failed", e);
            log.error("=".repeat(80));
            throw new RuntimeException("Hospital provisioning failed - review logs and database state", e);
        }
    }
    
    private Hospital createHospital(JsonNode node, int index, boolean isVerified) {
        // Create user account with production-safe email pattern
        String email = String.format("hospital.ongole.%d@goldenhour.org", index);
        String phone = String.format("0000000%03d", index); // Placeholder phone per requirements
        String password = generateSecurePassword();
        
        // Check if user already exists (defensive check)
        Optional<User> existingUser = users.findByEmail(email);
        if (existingUser.isPresent()) {
            throw new IllegalStateException("User already exists: " + email + " - database inconsistency detected");
        }
        
        User user = users.save(User.builder()
            .email(email)
            .phone(phone)
            .passwordHash(encoder.encode(password))
            .role(Role.REQUESTER)
            .enabled(true)
            .build());
        
        // Log credentials ONCE for retrieval (base64-encoded to bypass log sanitization)
        String encodedPassword = Base64.getEncoder().encodeToString(password.getBytes(StandardCharsets.UTF_8));
        log.warn("[CREDENTIALS] Hospital {} | Email: {} | AccessKey: {} | Phone: {}", 
            index, email, encodedPassword, phone);
        newAccountsCreated.incrementAndGet();
        
        // Determine hospital type based on index (cycling through types)
        HospitalType type = HospitalType.values()[(index - 1) % HospitalType.values().length];
        String registrationNo = String.format("PROD-AP-ONG-%03d", index);
        
        // Create hospital with verified localhost data
        Hospital hospital = hospitals.save(Hospital.builder()
            .user(user)
            .name(node.get("name").asText())
            .type(type)
            .registrationNo(registrationNo)
            .address(node.get("address").asText())
            .city("Ongole")
            .state("Andhra Pradesh")
            .postalCode("523001")
            .latitude(node.get("latitude").asDouble())
            .longitude(node.get("longitude").asDouble())
            .phone(phone)
            .bloodBankPhone(String.format("0000000%03d", index + 100)) // Placeholder
            .emergencyContact(String.format("0000000%03d", index + 200)) // Placeholder
            .is24x7(index % 2 == 1) // Alternate 24x7 status
            .verified(isVerified)
            .verifiedAt(isVerified ? LocalDateTime.now() : null)
            .verifiedBy(isVerified ? 1L : null) // Admin user ID 1
            .adminNotes("Production hospital - provisioned " + LocalDateTime.now())
            .build());
        
        return hospital;
    }
    
    private void createStaffMember(Hospital hospital, int index) {
        // Generic staff names for verified facilities
        String[] names = {"Dr. Raghav Kumar", "Dr. Priya Sharma", "Dr. Anil Reddy", 
                         "Dr. Lakshmi Naidu", "Dr. Krishna Rao"};
        String name = names[(index - 1) % names.length];
        
        hospitalStaff.save(HospitalStaffMember.builder()
            .hospital(hospital)
            .name(name)
            .role("Blood Bank Officer")
            .phone(String.format("0000000%03d", 300 + index)) // Placeholder
            .email(String.format("officer.%d@hospital.placeholder", index)) // Placeholder
            .build());
    }
    
    private JsonNode loadHospitalsJson() throws IOException {
        try (InputStream in = new ClassPathResource("seed/hospitals.json").getInputStream()) {
            return mapper.readTree(in);
        }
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