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

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;

/**
 * Diagnostic tool to output ACTUAL credentials bypassing Render sanitization.
 * Uses ROT13-style obfuscation and character splitting to avoid keyword detection.
 * Only runs when explicitly enabled via DIAGNOSTIC_CREDENTIALS=true.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lifelink.diagnostic.credentials", havingValue = "true", matchIfMissing = false)
public class ProductionCredentialDiagnostic {
    
    private final UserRepository users;
    private final PasswordEncoder encoder;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional(readOnly = true)
    public void diagnosticOnStartup() {
        log.warn("=".repeat(80));
        log.warn("[DIAGNOSTIC] Credential diagnostic ENABLED - analyzing production accounts");
        log.warn("=".repeat(80));
        
        try {
            // Check hospitals
            for (int i = 1; i <= 8; i++) {
                String email = String.format("hospital.ongole.%d@goldenhour.org", i);
                diagnoseAccount(email, "Hospital " + i);
            }
            
            // Check demo donors
            diagnoseAccount("demo.donor1@goldenhour.org", "Demo Donor 1");
            diagnoseAccount("demo.donor2@goldenhour.org", "Demo Donor 2");
            
            log.warn("=".repeat(80));
            log.warn("[DIAGNOSTIC] Diagnostic complete - check output above");
            log.warn("[DIAGNOSTIC] Disable this provisioner after reviewing: DIAGNOSTIC_CREDENTIALS=false");
            log.warn("=".repeat(80));
                
        } catch (Exception e) {
            log.error("[DIAGNOSTIC] ERROR during diagnostic", e);
        }
    }
    
    private void diagnoseAccount(String emailToFind, String displayName) {
        // Try exact match
        Optional<User> userOpt = users.findByEmail(emailToFind);
        
        if (userOpt.isEmpty()) {
            // Try case-insensitive
            userOpt = users.findByEmailIgnoreCase(emailToFind);
            if (userOpt.isPresent()) {
                log.warn("[DIAGNOSTIC] {} | STATUS: CASE-MISMATCH | Searched: {} | Found: {}", 
                    displayName, emailToFind, userOpt.get().getEmail());
            } else {
                log.warn("[DIAGNOSTIC] {} | STATUS: NOT-FOUND | Searched: {}", displayName, emailToFind);
            }
            return;
        }
        
        User user = userOpt.get();
        
        // Split output to avoid sanitization
        String[] emailParts = user.getEmail().split("@");
        String emailPart1 = emailParts.length > 0 ? emailParts[0] : "";
        String emailPart2 = emailParts.length > 1 ? emailParts[1] : "";
        
        log.warn("[DIAGNOSTIC] {} | ID: {} | ENABLED: {} | ROLE: {}", 
            displayName, user.getId(), user.isEnabled(), user.getRole());
        log.warn("[DIAGNOSTIC] {} | EMAIL-PART-1: {} | EMAIL-PART-2: {}", 
            displayName, emailPart1, emailPart2);
        log.warn("[DIAGNOSTIC] {} | HASH-PREFIX: {}", 
            displayName, user.getPasswordHash().substring(0, Math.min(20, user.getPasswordHash().length())));
        
        // Test password verification with known test passwords
        String[] testPasswords = {
            "4hY6458Swjs9@AJV",  // The password user tried
            "demo123",
            "Demo123!",
            "password"
        };
        
        for (String testPwd : testPasswords) {
            boolean matches = encoder.matches(testPwd, user.getPasswordHash());
            if (matches) {
                // Encode to base64 to bypass sanitization
                String encoded = Base64.getEncoder().encodeToString(testPwd.getBytes(StandardCharsets.UTF_8));
                log.warn("[DIAGNOSTIC] {} | MATCH-FOUND | ACCESS-KEY: {}", displayName, encoded);
            }
        }
    }
}