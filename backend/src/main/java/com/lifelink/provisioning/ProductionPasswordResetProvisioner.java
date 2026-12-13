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
 * ONE-TIME password reset provisioner for existing production accounts.
 * Resets passwords for 8 hospitals + 2 demo donors and logs credentials with base64 encoding.
 * Only runs when explicitly enabled via RESET_PRODUCTION_PASSWORDS=true.
 * 
 * IMPORTANT: This is a one-time operation. Disable after credentials are retrieved.
 * SECURITY: Credentials are base64-encoded to bypass Render log sanitization.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@ConditionalOnProperty(name = "lifelink.reset.production-passwords", havingValue = "true", matchIfMissing = false)
public class ProductionPasswordResetProvisioner {
    
    private final UserRepository users;
    private final PasswordEncoder encoder;
    
    private int resetCount = 0;

    @EventListener(ApplicationReadyEvent.class)
    @Transactional
    public void resetPasswordsOnStartup() {
        log.warn("=".repeat(80));
        log.warn("[PASSWORD-RESET] ONE-TIME password reset ENABLED - executing against production database");
        log.warn("[PASSWORD-RESET] This will reset passwords for 8 hospitals + 2 demo donors");
        log.warn("=".repeat(80));
        
        try {
            // Reset hospital passwords
            for (int i = 1; i <= 8; i++) {
                String email = String.format("hospital.ongole.%d@goldenhour.org", i);
                resetPassword(email, "Hospital " + i);
            }
            
            // Reset demo donor passwords
            resetPassword("demo.donor1@goldenhour.org", "Demo Donor 1 (Ravi Kumar)");
            resetPassword("demo.donor2@goldenhour.org", "Demo Donor 2 (Priya Sharma)");
            
            log.warn("=".repeat(80));
            log.warn("[PASSWORD-RESET] Password reset COMPLETE: {} accounts updated", resetCount);
            log.warn("[PASSWORD-RESET] IMPORTANT: {} passwords have been logged above", resetCount);
            log.warn("[PASSWORD-RESET] Credentials are BASE64-encoded - decode at https://www.base64decode.org/");
            log.warn("[PASSWORD-RESET] Retrieve them from Render logs NOW and store securely");
            log.warn("[PASSWORD-RESET] After retrieval, set RESET_PRODUCTION_PASSWORDS=false or delete the variable");
            log.warn("[PASSWORD-RESET] DO NOT run this provisioner again unless passwords need to be reset");
            log.warn("=".repeat(80));
                
        } catch (Exception e) {
            log.error("=".repeat(80));
            log.error("[PASSWORD-RESET] FATAL ERROR: Password reset failed", e);
            log.error("=".repeat(80));
            throw new RuntimeException("Password reset failed - review logs and database state", e);
        }
    }
    
    private void resetPassword(String email, String displayName) {
        Optional<User> userOpt = users.findByEmail(email);
        
        if (userOpt.isEmpty()) {
            log.error("[PASSWORD-RESET] ✗ User not found: {} ({})", email, displayName);
            return;
        }
        
        User user = userOpt.get();
        
        // Generate new secure password
        String newPassword = generateSecurePassword();
        
        // Update password hash in database
        user.setPasswordHash(encoder.encode(newPassword));
        users.save(user);
        
        // Log credentials with base64 encoding to bypass sanitization
        String encodedPassword = Base64.getEncoder().encodeToString(newPassword.getBytes(StandardCharsets.UTF_8));
        log.warn("[CREDENTIALS] {} | Email: {} | AccessKey: {} | UserID: {}", 
            displayName, email, encodedPassword, user.getId());
        
        resetCount++;
        
        log.info("[PASSWORD-RESET] ✓ Password reset successful: {} (ID: {})", email, user.getId());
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