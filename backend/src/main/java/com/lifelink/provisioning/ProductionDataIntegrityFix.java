package com.lifelink.provisioning;

import com.lifelink.entity.*;
import com.lifelink.repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.util.Optional;

/**
 * ONE-TIME data integrity fix for hospital-user relationship.
 * Links existing Hospital records to correct User records by email matching.
 * Only runs when explicitly enabled via FIX_HOSPITAL_USER_LINK=true.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lifelink.fix.hospital-user-link", havingValue = "true", matchIfMissing = false)
public class ProductionDataIntegrityFix {
    
    private final UserRepository users;
    private final HospitalRepository hospitals;
    private final DonorProfileRepository donors;
    
    private int hospitalsFixed = 0;
    private int donorsFixed = 0;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void fixDataIntegrity() {
        log.warn("=".repeat(80));
        log.warn("[DATA-FIX] Data integrity fix ENABLED - repairing hospital-user relationships");
        log.warn("=".repeat(80));
        
        try {
            // Fix hospital-user links for 8 Ongole hospitals
            for (int i = 1; i <= 8; i++) {
                String email = String.format("hospital.ongole.%d@goldenhour.org", i);
                fixHospitalUserLink(email, i);
            }
            
            // Fix donor profile links for 2 demo donors
            fixDonorUserLink("demo.donor1@goldenhour.org", "Demo Donor 1");
            fixDonorUserLink("demo.donor2@goldenhour.org", "Demo Donor 2");
            
            log.warn("=".repeat(80));
            log.warn("[DATA-FIX] Data integrity fix COMPLETE");
            log.warn("[DATA-FIX] Hospitals fixed: {}", hospitalsFixed);
            log.warn("[DATA-FIX] Donor profiles fixed: {}", donorsFixed);
            log.warn("[DATA-FIX] After verification, set FIX_HOSPITAL_USER_LINK=false or delete the variable");
            log.warn("=".repeat(80));
                
        } catch (Exception e) {
            log.error("=".repeat(80));
            log.error("[DATA-FIX] FATAL ERROR: Data integrity fix failed", e);
            log.error("=".repeat(80));
            throw new RuntimeException("Data integrity fix failed - review logs and database state", e);
        }
    }
    
    private void fixHospitalUserLink(String email, int index) {
        // Find the user account by email
        Optional<User> userOpt = users.findByEmail(email);
        if (userOpt.isEmpty()) {
            log.error("[DATA-FIX] ✗ User not found for hospital {}: {}", index, email);
            return;
        }
        
        User user = userOpt.get();
        
        // Find hospital by name and city
        String[] hospitalNames = {
            "Government General Hospital (RIMS), Ongole",
            "Ramesh Hospitals, Ongole",
            "Sri Sai Hospital, Ongole",
            "Amaravathi Hospital, Ongole",
            "Sri Lakshmi Narasimha Hospital, Ongole",
            "Vasavi Hospital, Ongole",
            "Sunrise Hospital, Ongole",
            "Mother and Child Care Centre, Ongole"
        };
        
        String hospitalName = hospitalNames[index - 1];
        Optional<Hospital> hospitalOpt = hospitals.findByNameAndCity(hospitalName, "Ongole");
        
        if (hospitalOpt.isEmpty()) {
            log.error("[DATA-FIX] ✗ Hospital not found: {}", hospitalName);
            return;
        }
        
        Hospital hospital = hospitalOpt.get();
        
        // Check if link is already correct
        if (hospital.getUser().getId().equals(user.getId())) {
            log.info("[DATA-FIX] ✓ Hospital {} already linked correctly (User ID: {})", 
                index, user.getId());
            return;
        }
        
        // Fix the link
        Long oldUserId = hospital.getUser().getId();
        hospital.setUser(user);
        hospitals.save(hospital);
        hospitalsFixed++;
        
        log.warn("[DATA-FIX] ✓ Fixed Hospital {} | Name: {} | Old User ID: {} → New User ID: {}", 
            index, hospitalName, oldUserId, user.getId());
    }
    
    private void fixDonorUserLink(String email, String displayName) {
        // Find the user account by email
        Optional<User> userOpt = users.findByEmail(email);
        if (userOpt.isEmpty()) {
            log.error("[DATA-FIX] ✗ User not found for donor: {} ({})", email, displayName);
            return;
        }
        
        User user = userOpt.get();
        
        // Find donor profile - try by user_id first, then by email pattern matching
        Optional<DonorProfile> donorOpt = donors.findByUser_Id(user.getId());
        
        if (donorOpt.isEmpty()) {
            log.error("[DATA-FIX] ✗ Donor profile not found for: {} (User ID: {})", displayName, user.getId());
            return;
        }
        
        DonorProfile donor = donorOpt.get();
        
        // Check if link is already correct
        if (donor.getUser().getId().equals(user.getId())) {
            log.info("[DATA-FIX] ✓ Donor {} already linked correctly (User ID: {})", 
                displayName, user.getId());
            return;
        }
        
        // Fix the link (though this shouldn't be needed if found by user_id)
        Long oldUserId = donor.getUser().getId();
        donor.setUser(user);
        donors.save(donor);
        donorsFixed++;
        
        log.warn("[DATA-FIX] ✓ Fixed Donor | Name: {} | Old User ID: {} → New User ID: {}", 
            displayName, oldUserId, user.getId());
    }
}