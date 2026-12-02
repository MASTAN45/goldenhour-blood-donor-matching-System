package com.lifelink.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.env.EnvironmentPostProcessor;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

import java.util.HashMap;
import java.util.Map;

/**
 * Ensures email configuration aliases and defaults are seamlessly applied:
 * 1. Promotes email.provider to 'brevo' if a Brevo API key is present and no provider was explicitly configured.
 * 2. Aliases MAIL_FROM_EMAIL to email.from.email if EMAIL_FROM is not explicitly specified.
 * 3. Runs with lowest precedence so system environment variables and explicit properties always override.
 */
public class EmailEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

    @Override
    public void postProcessEnvironment(ConfigurableEnvironment environment, SpringApplication application) {
        String provider = environment.getProperty("EMAIL_PROVIDER");
        if (provider == null || provider.isBlank()) {
            provider = environment.getProperty("email.provider");
        }

        String apiKey = environment.getProperty("BREVO_API_KEY");
        if (apiKey == null || apiKey.isBlank()) {
            apiKey = environment.getProperty("email.brevo.api-key");
        }

        Map<String, Object> defaults = new HashMap<>();

        // If provider not explicitly set to 'log', but a Brevo API key is present, default provider to 'brevo'
        if ((provider == null || provider.isBlank()) && apiKey != null && !apiKey.isBlank()) {
            defaults.put("email.provider", "brevo");
        }

        // Support MAIL_FROM_EMAIL alias
        String mailFrom = environment.getProperty("MAIL_FROM_EMAIL");
        String emailFrom = environment.getProperty("EMAIL_FROM");
        if ((emailFrom == null || emailFrom.isBlank()) && mailFrom != null && !mailFrom.isBlank()) {
            defaults.put("email.from.email", mailFrom);
        }

        if (!defaults.isEmpty()) {
            environment.getPropertySources().addLast(new MapPropertySource("emailAutoConfigurationDefaults", defaults));
        }
    }

    @Override
    public int getOrder() {
        return Ordered.LOWEST_PRECEDENCE;
    }
}
