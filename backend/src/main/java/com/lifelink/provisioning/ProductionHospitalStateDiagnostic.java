package com.lifelink.provisioning;

import com.lifelink.entity.*;
import com.lifelink.repository.*;
import com.lifelink.service.AdminService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;

import java.util.Optional;

/**
 * Diagnostic to check actual hospital states in database.
 * Only runs when explicitly enabled via CHECK_HOSPITAL_STATE=true.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lifelink.check.hospital-state", havingValue = "true", matchIfMissing = false)
public class ProductionHospitalStateDiagnostic {
    
    private final HospitalRepository hospitals;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional(readOnly = true)
    public void checkHospitalStates() {
        log.warn("=".repeat(80));
        log.warn("[HOSPITAL-STATE] Checking hospital verification states");
        log.warn("=".repeat(80));
        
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
        
        for (int i = 0; i < hospitalNames.length; i++) {
            String name = hospitalNames[i];
            Optional<Hospital> hospitalOpt = hospitals.findByNameAndCity(name, "Ongole");
            
            if (hospitalOpt.isEmpty()) {
                log.error("[HOSPITAL-STATE] ✗ Hospital {} not found in database", i + 1);
                continue;
            }
            
            Hospital h = hospitalOpt.get();
            String status = AdminService.statusOf(h);
            
            log.warn("[HOSPITAL-STATE] Hospital {} | ID: {} | User ID: {} | Verified: {} | Status: {} | Name: {}", 
                i + 1, h.getId(), h.getUser().getId(), h.isVerified(), status, h.getName());
            
            if (h.getRejectionReason() != null) {
                log.warn("[HOSPITAL-STATE]   └─ Rejection Reason: {}", h.getRejectionReason());
            }
        }
        
        log.warn("=".repeat(80));
        log.warn("[HOSPITAL-STATE] Diagnostic complete - disable with CHECK_HOSPITAL_STATE=false");
        log.warn("=".repeat(80));
    }
}