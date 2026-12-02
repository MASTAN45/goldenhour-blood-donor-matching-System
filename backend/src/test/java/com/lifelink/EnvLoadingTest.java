package com.lifelink;

import com.lifelink.chat.GeminiClient;
import com.lifelink.service.EmailSenderService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.env.Environment;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Guard Test: Asserts that .env configuration files are resolved via spring.config.import,
 * and that real system properties/environment variables strictly take precedence over .env.
 */
class EnvLoadingTest {

    @TempDir
    Path tempDir;

    @Test
    @DisplayName("Temporary .env file is resolved via spring.config.import")
    void testEnvFileResolution() throws IOException {
        Path envFile = tempDir.resolve(".env");
        Files.writeString(envFile, """
                EMAIL_PROVIDER=brevo
                BREVO_API_KEY=test-mock-key-from-env-file
                MAIL_FROM_EMAIL=alerts@goldenhour-test.org
                """);

        String importLocation = "optional:file:" + envFile.toAbsolutePath().toString().replace("\\", "/") + "[.properties]";

        new ApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.config.import=" + importLocation)
                .run(context -> {
                    Environment env = context.getEnvironment();
                    assertEquals("brevo", env.getProperty("EMAIL_PROVIDER"));
                    assertEquals("test-mock-key-from-env-file", env.getProperty("BREVO_API_KEY"));
                    assertEquals("alerts@goldenhour-test.org", env.getProperty("MAIL_FROM_EMAIL"));
                });
    }

    @Test
    @DisplayName("System properties override values defined in .env file")
    void testSystemVariableOverride() throws IOException {
        Path envFile = tempDir.resolve(".env");
        Files.writeString(envFile, """
                BREVO_API_KEY=original-env-key
                MAIL_FROM_EMAIL=env-email@goldenhour.org
                """);

        String importLocation = "optional:file:" + envFile.toAbsolutePath().toString().replace("\\", "/") + "[.properties]";

        System.setProperty("BREVO_API_KEY", "system-override-priority-key");
        try {
            new ApplicationContextRunner()
                    .withInitializer(new ConfigDataApplicationContextInitializer())
                    .withPropertyValues("spring.config.import=" + importLocation)
                    .run(context -> {
                        Environment env = context.getEnvironment();
                        assertEquals("system-override-priority-key", env.getProperty("BREVO_API_KEY"),
                                "System property must override property loaded from .env file");
                    });
        } finally {
            System.clearProperty("BREVO_API_KEY");
        }
    }

    @Test
    @DisplayName("EmailSenderService startup checks identify missing variables vs active brevo")
    void testEmailSenderMissingVariablesLogic() {
        EmailSenderService service = new EmailSenderService(null, null, null);

        // When nothing configured (blank keys and default local email)
        List<String> missing = service.getMissingVariables();
        assertTrue(missing.contains("BREVO_API_KEY"), "Must report missing BREVO_API_KEY when key is empty");
        assertTrue(missing.contains("MAIL_FROM_EMAIL"), "Must report missing MAIL_FROM_EMAIL when using default local domain");

        // Domain extraction check
        assertEquals("goldenhour.org", service.extractDomain("noreply@goldenhour.org"));
        assertEquals("gmail.com", service.extractDomain("shaikmastanvali0823@gmail.com"));
        assertEquals("unknown", service.extractDomain("invalid-email-no-at"));
    }

    @Test
    @DisplayName("GEMINI_API_KEY and GEMINI_MODEL are resolved from .env and GeminiClient is OFF without keys")
    void testGeminiEnvLoadingAndOffState() throws IOException {
        Path envFile = tempDir.resolve(".env");
        Files.writeString(envFile, """
                GEMINI_API_KEY=test-gemini-env-value
                GEMINI_MODEL=gemini-2.0-flash
                """);

        String importLocation = "optional:file:" + envFile.toAbsolutePath().toString().replace("\\", "/") + "[.properties]";

        new ApplicationContextRunner()
                .withInitializer(new ConfigDataApplicationContextInitializer())
                .withPropertyValues("spring.config.import=" + importLocation)
                .run(context -> {
                    Environment env = context.getEnvironment();
                    assertEquals("test-gemini-env-value", env.getProperty("GEMINI_API_KEY"));
                    assertEquals("gemini-2.0-flash", env.getProperty("GEMINI_MODEL"));
                });

        GeminiClient offClient = new GeminiClient();
        offClient.init();
        assertFalse(offClient.isEnabled(), "GeminiClient must safely initialize OFF when key/model missing");
    }
}
