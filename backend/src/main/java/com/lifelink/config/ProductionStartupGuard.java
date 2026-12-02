package com.lifelink.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Set;

@Slf4j
@Component
@RequiredArgsConstructor
public class ProductionStartupGuard {
    private static final int MIN_SECRET_LENGTH = 32;
    private static final long MIN_ACCESS_EXPIRATION_MS = 15L * 60_000L;
    private static final long MAX_ACCESS_EXPIRATION_MS = 30L * 60_000L;

    private static final Set<String> KNOWN_DEFAULT_JWT_SECRETS = Set.of(
            "your-secret-key-min-256-bits-change-in-production-environment-use-environment-variable",
            "test-secret-key-min-256-bits-for-unit-testing-purposes-must-be-long-enough-32-bytes",
            "a-very-long-and-secure-secret-key-of-at-least-256-bits-for-testing",
            "change-me",
            "secret"
    );

    private static final Set<String> KNOWN_DEFAULT_DB_PASSWORDS = Set.of(
            "lifelink@123",
            "password",
            "root",
            "admin",
            "lifelink",
            "123456",
            "change_me_strong_db_password"
    );

    private static final Set<String> KNOWN_DEFAULT_APP_SECRETS = Set.of(
            "dev-secret-key-change-in-production-minimum-32-characters-required",
            "test-secret-key-for-testing-only-minimum-32-chars-required"
    );

    private final Environment env;

    @EventListener(ApplicationReadyEvent.class)
    public void validateProductionConfig() {
        boolean isProd = env.matchesProfiles("prod")
                || "prod".equalsIgnoreCase(env.getProperty("spring.profiles.active", ""));
        if (!isProd) {
            log.info("Not production profile, skipping production startup guard");
            return;
        }

        List<String> errors = new ArrayList<>();

        String jwtSecret = env.getProperty("jwt.secret", "");
        if (jwtSecret.isBlank() || jwtSecret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_LENGTH) {
            errors.add("JWT_SECRET is missing or under " + MIN_SECRET_LENGTH + " bytes");
        } else if (KNOWN_DEFAULT_JWT_SECRETS.contains(jwtSecret.trim())) {
            errors.add("JWT_SECRET equals a known development/test default");
        }

        String appSecret = env.getProperty("app.secret-key", "");
        if (appSecret.isBlank() || appSecret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_LENGTH
                || KNOWN_DEFAULT_APP_SECRETS.contains(appSecret.trim())) {
            errors.add("APP_SECRET_KEY is missing, too short, or equals a known default");
        }

        String totpKey = env.getProperty("admin.totp.encryption-key", "").trim();
        if (totpKey.isBlank()
                || totpKey.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_LENGTH
                || totpKey.startsWith("CHANGE_ME")
                || KNOWN_DEFAULT_APP_SECRETS.contains(totpKey)) {
            errors.add("ADMIN_TOTP_ENCRYPTION_KEY is missing, under 32 bytes, or equals a placeholder/default");
        }

        String dbUrl = env.getProperty("spring.datasource.url", "").trim();
        if (dbUrl.isEmpty()) {
            errors.add("DB_URL must not be blank in production");
        } else {
            String lowerUrl = dbUrl.toLowerCase();
            if (lowerUrl.contains("usessl=false") || lowerUrl.contains("sslmode=disabled")) {
                errors.add("DB_URL must not disable SSL/TLS in production");
            }
            if (lowerUrl.contains("allowpublickeyretrieval=true")) {
                errors.add("DB_URL must not enable allowPublicKeyRetrieval in production");
            }
            boolean hasSslMode = lowerUrl.contains("sslmode=required")
                    || lowerUrl.contains("sslmode=verify_ca")
                    || lowerUrl.contains("sslmode=verify_identity");
            boolean hasLegacySsl = lowerUrl.contains("usessl=true") && lowerUrl.contains("requiressl=true");
            if (!hasSslMode && !hasLegacySsl) {
                errors.add("DB_URL must require SSL/TLS in production (useSSL=true&requireSSL=true or sslMode=REQUIRED/VERIFY_CA/VERIFY_IDENTITY)");
            }
        }

        if (!env.getProperty("spring.flyway.clean-disabled", Boolean.class, false)) {
            errors.add("spring.flyway.clean-disabled must be true in production");
        }

        String dbPassword = env.getProperty("spring.datasource.password", "");
        if (dbPassword.isBlank() || KNOWN_DEFAULT_DB_PASSWORDS.contains(dbPassword.trim().toLowerCase())) {
            errors.add("DB_PASSWORD is missing or equals a known insecure default");
        }

        String corsOrigins = env.getProperty("cors.origins", "");
        List<String> origins = Arrays.stream(corsOrigins.split(","))
                .map(String::trim)
                .filter(s -> !s.isEmpty())
                .toList();
        if (origins.isEmpty()) {
            errors.add("CORS_ORIGINS must not be blank in production");
        }
        if (origins.stream().anyMatch(o -> o.contains("*"))) {
            errors.add("CORS_ORIGINS contains wildcard (*)");
        }
        if (origins.stream().anyMatch(o -> o.contains("localhost") || o.contains("127.0.0.1"))) {
            errors.add("CORS_ORIGINS contains localhost/127.0.0.1");
        }
        if (origins.stream().anyMatch(o -> !o.startsWith("https://"))) {
            errors.add("CORS_ORIGINS must use https:// origins only in production");
        }

        
        // Validate FRONTEND_URL for email links
        String frontendUrl = env.getProperty("app.base-url", "").trim();
        if (frontendUrl.isEmpty() || frontendUrl.contains("localhost") || frontendUrl.contains("127.0.0.1")) {
            errors.add("FRONTEND_URL (app.base-url) must be set to the production Vercel URL, not localhost");
        }
        if (!frontendUrl.startsWith("https://")) {
            errors.add("FRONTEND_URL must use https://");
        }

        if (env.getProperty("lifelink.seed.enabled", Boolean.class, false)) {
            errors.add("lifelink.seed.enabled must be false in production");
        }

        if (env.getProperty("lifelink.demo-logins.enabled", Boolean.class, false)
                || Boolean.parseBoolean(env.getProperty("VITE_SHOW_DEMO_LOGINS", "false"))) {
            errors.add("Demo logins must be disabled in production");
        }

        String emailProvider = env.getProperty("email.provider", "log").trim();
        if ("brevo".equalsIgnoreCase(emailProvider)) {
            String brevoKey = env.getProperty("email.brevo.api-key", "").trim();
            String fromEmail = env.getProperty("email.from.email", "").trim();
            if (brevoKey.isEmpty() || "mock-test-key".equalsIgnoreCase(brevoKey)
                    || brevoKey.startsWith("CHANGE_ME")) {
                errors.add("EMAIL_PROVIDER=brevo requires a valid BREVO_API_KEY");
            }
            if (fromEmail.isEmpty() || fromEmail.endsWith(".local") || fromEmail.endsWith(".test")) {
                errors.add("EMAIL_PROVIDER=brevo requires a valid verified sender email (MAIL_FROM_EMAIL)");
            }
        }

        boolean turnstileEnabled = env.getProperty("lifelink.turnstile.enabled", Boolean.class, false);
        if (turnstileEnabled) {
            String turnstileSecret = env.getProperty("lifelink.turnstile.secret-key", "").trim();
            if (turnstileSecret.isEmpty() || turnstileSecret.startsWith("CHANGE_ME")) {
                errors.add("Turnstile is enabled without TURNSTILE_SECRET_KEY");
            }
        }

        String actuatorInclude = env.getProperty("management.endpoints.web.exposure.include", "").trim();
        if (!"health".equalsIgnoreCase(actuatorInclude)) {
            errors.add("Actuator must expose only 'health' in production (got: '" + actuatorInclude + "')");
        }

        boolean swaggerOn = env.getProperty("springdoc.swagger-ui.enabled", Boolean.class, false)
                || env.getProperty("springdoc.api-docs.enabled", Boolean.class, false);
        if (swaggerOn) {
            errors.add("Swagger / OpenAPI docs must be disabled in production");
        }

        long jwtExpMs = env.getProperty("jwt.expiration", Long.class, 0L);
        if (jwtExpMs < MIN_ACCESS_EXPIRATION_MS || jwtExpMs > MAX_ACCESS_EXPIRATION_MS) {
            errors.add("jwt.expiration must be between 15 and 30 minutes (got " + jwtExpMs + " ms)");
        }

        if (!errors.isEmpty()) {
            log.error("PRODUCTION STARTUP VALIDATION FAILED: {}", String.join("; ", errors));
            throw new IllegalStateException("Production configuration validation failed: " + String.join("; ", errors));
        }

        log.info("Production startup guard passed");
    }
}

