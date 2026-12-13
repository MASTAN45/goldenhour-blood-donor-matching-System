package com.lifelink.provisioning;

import com.lifelink.entity.Hospital;
import com.lifelink.repository.HospitalRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.time.LocalDateTime;
import java.util.List;

/**
 * ONE-TIME fix to mark first 5 Ongole hospitals as verified.
 * Fast and simple - no diagnostics, just direct updates.
 * Only runs when explicitly enabled via VERIFY_ONGOLE_HOSPITALS=true.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lifelink.verify.ongole-hospitals", havingValue = "true", matchIfMissing = false)
public class ProductionHospitalVerificationFix {
    
    private final HospitalRepository hospitals;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void verifyHospitals() {
        log.warn("[VERIFY-FIX] Verifying first 5 Ongole hospitals");
        
        String[] names = {
            "Government General Hospital (RIMS), Ongole",
            "Ramesh Hospitals, Ongole",
            "Sri Sai Hospital, Ongole",
            "Amaravathi Hospital, Ongole",
            "Sri Lakshmi Narasimha Hospital, Ongole"
        };
        
        int updated = 0;
        for (String name : names) {
            List<Hospital> found = hospitals.findAll().stream()
                .filter(h -> h.getName().equals(name) && h.getCity().equals("Ongole"))
                .toList();
            
            if (!found.isEmpty()) {
                Hospital h = found.get(0);
                if (!h.isVerified()) {
                    h.setVerified(true);
                    h.setVerifiedAt(LocalDateTime.now());
                    h.setVerifiedBy(1L);
                    hospitals.save(h);
                    updated++;
                    log.warn("[VERIFY-FIX] ✓ Verified: {}", name);
                }
            }
        }
        
        log.warn("[VERIFY-FIX] Complete - {} hospitals verified. Disable with VERIFY_ONGOLE_HOSPITALS=false", updated);
    }
}