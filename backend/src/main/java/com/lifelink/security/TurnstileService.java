package com.lifelink.security;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.util.Map;

/**
 * Verifies Cloudflare Turnstile tokens when {@code lifelink.turnstile.enabled=true}.
 * In dev/test profiles where Turnstile is disabled, checks are skipped.
 */
@Slf4j
@Service
public class TurnstileService {

    private static final String SITEVERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";

    @FunctionalInterface
    public interface SiteVerifier {
        boolean verify(String secretKey, String token, String remoteIp);
    }

    private final boolean enabled;
    private final String secretKey;
    private final SiteVerifier verifier;

    @Autowired
    public TurnstileService(
            @Value("${lifelink.turnstile.enabled:false}") boolean enabled,
            @Value("${lifelink.turnstile.secret-key:}") String secretKey) {
        this(enabled, secretKey, defaultVerifier());
    }

    public TurnstileService(boolean enabled, String secretKey, SiteVerifier verifier) {
        this.enabled = enabled;
        this.secretKey = secretKey != null ? secretKey.trim() : "";
        this.verifier = verifier;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void verifyIfEnabled(String token, String remoteIp) {
        if (!enabled) {
            return;
        }
        if (secretKey.isEmpty()) {
            throw new IllegalStateException("Turnstile is enabled without TURNSTILE_SECRET_KEY");
        }
        if (token == null || token.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CAPTCHA verification required");
        }
        boolean ok;
        try {
            ok = verifier.verify(secretKey, token.trim(), remoteIp);
        } catch (Exception ex) {
            log.warn("Turnstile verification request failed: {}", ex.getMessage());
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CAPTCHA verification failed");
        }
        if (!ok) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "CAPTCHA verification failed");
        }
    }

    private static SiteVerifier defaultVerifier() {
        RestTemplate rest = new RestTemplate();
        return (secret, token, remoteIp) -> {
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("secret", secret);
            form.add("response", token);
            if (remoteIp != null && !remoteIp.isBlank()) {
                form.add("remoteip", remoteIp);
            }
            HttpEntity<MultiValueMap<String, String>> entity = new HttpEntity<>(form, headers);
            try {
                @SuppressWarnings("unchecked")
                Map<String, Object> response = rest.postForObject(SITEVERIFY_URL, entity, Map.class);
                return response != null && Boolean.TRUE.equals(response.get("success"));
            } catch (RestClientException e) {
                throw new IllegalStateException("Turnstile upstream error", e);
            }
        };
    }
}
