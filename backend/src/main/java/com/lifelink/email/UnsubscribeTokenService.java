package com.lifelink.email;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Generates and validates signed unsubscribe tokens.
 * Format: userId:timestamp:signature
 */
@Service
public class UnsubscribeTokenService {
    
    @Value("${app.secret-key}")
    private String secretKey;
    
    public String generateToken(Long userId) {
        long timestamp = System.currentTimeMillis();
        String payload = userId + ":" + timestamp;
        String signature = sign(payload);
        return Base64.getUrlEncoder().encodeToString((payload + ":" + signature).getBytes());
    }
    
    public Long validateToken(String token) {
        try {
            String decoded = new String(Base64.getUrlDecoder().decode(token), StandardCharsets.UTF_8);
            String[] parts = decoded.split(":");
            
            if (parts.length != 3) return null;
            
            Long userId = Long.parseLong(parts[0]);
            String payload = parts[0] + ":" + parts[1];
            String signature = parts[2];
            
            if (!sign(payload).equals(signature)) {
                return null;
            }
            
            return userId;
        } catch (Exception e) {
            return null;
        }
    }
    
    private String sign(String payload) {
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            SecretKeySpec keySpec = new SecretKeySpec(secretKey.getBytes(), "HmacSHA256");
            mac.init(keySpec);
            byte[] hash = mac.doFinal(payload.getBytes());
            return Base64.getEncoder().encodeToString(hash);
        } catch (Exception e) {
            throw new RuntimeException("Failed to sign token", e);
        }
    }
}
