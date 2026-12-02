package com.lifelink.config;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ProductionStartupGuardTest {

    private MockEnvironment validProdEnv() {
        return new MockEnvironment()
                .withProperty("spring.profiles.active", "prod")
                .withProperty("jwt.secret", "prod-jwt-secret-key-at-least-32-bytes-long-and-random-98234")
                .withProperty("app.secret-key", "prod-app-hmac-secret-key-at-least-32-bytes-long-74125")
                .withProperty("admin.totp.encryption-key", "prod-admin-totp-aes256-key-at-least-32-bytes-88219")
                .withProperty("spring.datasource.url", "jdbc:mysql://prod-db.internal:3306/goldenhour?useSSL=true&requireSSL=true&verifyServerCertificate=true")
                .withProperty("spring.datasource.password", "Str0ngProdDbPass!#2026")
                .withProperty("spring.flyway.clean-disabled", "true")
                .withProperty("cors.origins", "https://app.goldenhour.example")
                .withProperty("app.base-url", "https://app.goldenhour.example")
                .withProperty("lifelink.seed.enabled", "false")
                .withProperty("lifelink.demo-logins.enabled", "false")
                .withProperty("email.provider", "brevo")
                .withProperty("email.brevo.api-key", "brevo-live-secret-token-for-unit-test")
                .withProperty("email.from.email", "alerts@goldenhour.example")
                .withProperty("lifelink.turnstile.enabled", "true")
                .withProperty("lifelink.turnstile.secret-key", "turnstile-live-secret-for-unit-test")
                .withProperty("management.endpoints.web.exposure.include", "health")
                .withProperty("springdoc.swagger-ui.enabled", "false")
                .withProperty("springdoc.api-docs.enabled", "false")
                .withProperty("jwt.expiration", "900000");
    }

    @Test
    void validProductionConfigPasses() {
        MockEnvironment env = validProdEnv();
        env.setActiveProfiles("prod");
        assertThatCode(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .doesNotThrowAnyException();
    }

    @Test
    void nonProdProfileSkipsValidation() {
        MockEnvironment env = new MockEnvironment().withProperty("spring.profiles.active", "dev");
        assertThatCode(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsShortJwtSecret() {
        MockEnvironment env = validProdEnv().withProperty("jwt.secret", "too-short-secret");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void rejectsDefaultJwtSecret() {
        MockEnvironment env = validProdEnv().withProperty(
                "jwt.secret",
                "your-secret-key-min-256-bits-change-in-production-environment-use-environment-variable");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
    }

    @Test
    void rejectsDefaultDbPassword() {
        MockEnvironment env = validProdEnv().withProperty("spring.datasource.password", "LifeLink@123");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DB_PASSWORD");
    }

    @Test
    void rejectsWildcardCorsOrigin() {
        MockEnvironment env = validProdEnv().withProperty("cors.origins", "*");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CORS_ORIGINS");
    }

    @Test
    void rejectsLocalhostCorsOrigin() {
        MockEnvironment env = validProdEnv().withProperty("cors.origins", "http://localhost:5173");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("CORS_ORIGINS");
    }

    @Test
    void rejectsNonHttpsCorsOrigin() {
        MockEnvironment env = validProdEnv().withProperty("cors.origins", "http://app.goldenhour.example");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("https://");
    }

    @Test
    void rejectsSeedEnabledInProd() {
        MockEnvironment env = validProdEnv().withProperty("lifelink.seed.enabled", "true");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("seed.enabled");
    }

    @Test
    void rejectsDemoLoginsEnabledInProd() {
        MockEnvironment env = validProdEnv().withProperty("lifelink.demo-logins.enabled", "true");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Demo logins");
    }

    @Test
    void rejectsBrevoWithoutApiKey() {
        MockEnvironment env = validProdEnv().withProperty("email.brevo.api-key", "");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BREVO_API_KEY");
    }

    @Test
    void rejectsBrevoWithDefaultLocalSender() {
        MockEnvironment env = validProdEnv().withProperty("email.from.email", "noreply@goldenhour.local");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MAIL_FROM_EMAIL");
    }

    @Test
    void rejectsTurnstileEnabledWithoutSecret() {
        MockEnvironment env = validProdEnv().withProperty("lifelink.turnstile.secret-key", "");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Turnstile");
    }

    @Test
    void rejectsActuatorExposingMoreThanHealth() {
        MockEnvironment env = validProdEnv().withProperty("management.endpoints.web.exposure.include", "health,info,env");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Actuator");
    }

    @Test
    void rejectsSwaggerOrApiDocsEnabled() {
        MockEnvironment env = validProdEnv().withProperty("springdoc.swagger-ui.enabled", "true");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Swagger");

        MockEnvironment env2 = validProdEnv().withProperty("springdoc.api-docs.enabled", "true");
        assertThatThrownBy(() -> new ProductionStartupGuard(env2).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Swagger");
    }

    @Test
    void rejectsJwtExpirationOutside15To30Min() {
        MockEnvironment env = validProdEnv().withProperty("jwt.expiration", "86400000");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("jwt.expiration");
    }

    @Test
    void rejectsInsecureDbUrlWithoutTlsInProd() {
        MockEnvironment env = validProdEnv().withProperty("spring.datasource.url", "jdbc:mysql://prod-db.internal:3306/goldenhour");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SSL/TLS");
    }

    @Test
    void rejectsDisabledSslDbUrlInProd() {
        MockEnvironment env = validProdEnv().withProperty("spring.datasource.url", "jdbc:mysql://prod-db.internal:3306/goldenhour?useSSL=false");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("DB_URL");
    }

    @Test
    void rejectsFlywayCleanEnabledInProd() {
        MockEnvironment env = validProdEnv().withProperty("spring.flyway.clean-disabled", "false");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("clean-disabled");
    }

    @Test
    void rejectsMissingOrPlaceholderAdminTotpKeyInProd() {
        MockEnvironment missing = validProdEnv().withProperty("admin.totp.encryption-key", "");
        assertThatThrownBy(() -> new ProductionStartupGuard(missing).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_TOTP_ENCRYPTION_KEY");

        MockEnvironment placeholder = validProdEnv().withProperty("admin.totp.encryption-key", "CHANGE_ME_32_BYTE_BASE64_KEY_FOR_TOTP_SECRETS");
        assertThatThrownBy(() -> new ProductionStartupGuard(placeholder).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ADMIN_TOTP_ENCRYPTION_KEY");
    }

    @Test
    void rejectsMissingFrontendUrl() {
        MockEnvironment env = validProdEnv().withProperty("app.base-url", "");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FRONTEND_URL");
    }

    @Test
    void rejectsLocalhostFrontendUrl() {
        MockEnvironment env = validProdEnv().withProperty("app.base-url", "http://localhost:5173");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("FRONTEND_URL");
    }

    @Test
    void rejectsNonHttpsFrontendUrl() {
        MockEnvironment env = validProdEnv().withProperty("app.base-url", "http://app.goldenhour.example");
        assertThatThrownBy(() -> new ProductionStartupGuard(env).validateProductionConfig())
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("https://");
    }

    @Test
    void exceptionMessageNeverContainsSecretValues() {
        MockEnvironment env = validProdEnv()
                .withProperty("jwt.secret", "too-short")
                .withProperty("app.secret-key", "also-short");
        
        try {
            new ProductionStartupGuard(env).validateProductionConfig();
        } catch (IllegalStateException e) {
            String message = e.getMessage();
            // Secret values must NOT appear in the exception message
            assertThat(message).doesNotContain("too-short");
            assertThat(message).doesNotContain("also-short");
            assertThat(message).doesNotContain("brevo-live-secret");
            // But field NAMES should appear
            assertThat(message).contains("JWT_SECRET");
        }
    }
}
