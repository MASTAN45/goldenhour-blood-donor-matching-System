package com.lifelink.security;

import com.lifelink.config.ProductionStartupGuard;
import com.lifelink.config.SecurityConfig;
import com.lifelink.controller.CustomErrorController;
import com.lifelink.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.boot.actuate.autoconfigure.endpoint.EndpointAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.endpoint.web.WebEndpointAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.health.HealthContributorAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.health.HealthEndpointAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.web.server.ManagementContextAutoConfiguration;
import org.springframework.boot.actuate.autoconfigure.web.servlet.ServletManagementContextAutoConfiguration;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.autoconfigure.context.PropertyPlaceholderAutoConfiguration;
import org.springframework.boot.autoconfigure.http.HttpMessageConvertersAutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.JacksonAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.SecurityAutoConfiguration;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.DispatcherServletAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.ServletWebServerFactoryAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.WebMvcAutoConfiguration;
import org.springframework.boot.autoconfigure.web.servlet.error.ErrorMvcAutoConfiguration;
import org.springframework.boot.context.annotation.UserConfigurations;
import org.springframework.boot.test.context.ConfigDataApplicationContextInitializer;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ProdProfileSecurityTest {

    @Configuration
    static class ProdTestDeps {
        @Bean
        JwtService jwtService() {
            return new JwtService(
                    "prod-test-jwt-secret-key-at-least-32-bytes-long-99887766",
                    900_000L,
                    2_592_000_000L
            );
        }

        @Bean
        JwtAuthFilter jwtAuthFilter(JwtService jwtService) {
            return new JwtAuthFilter(jwtService);
        }

        @Bean
        ProductionStartupGuard productionStartupGuard(Environment env) {
            return new ProductionStartupGuard(env);
        }
    }

    private final WebApplicationContextRunner runner = new WebApplicationContextRunner()
            .withInitializer(new ConfigDataApplicationContextInitializer())
            .withConfiguration(AutoConfigurations.of(
                    PropertyPlaceholderAutoConfiguration.class,
                    JacksonAutoConfiguration.class,
                    HttpMessageConvertersAutoConfiguration.class,
                    DispatcherServletAutoConfiguration.class,
                    WebMvcAutoConfiguration.class,
                    ErrorMvcAutoConfiguration.class,
                    ServletWebServerFactoryAutoConfiguration.class,
                    SecurityAutoConfiguration.class,
                    UserDetailsServiceAutoConfiguration.class,
                    EndpointAutoConfiguration.class,
                    WebEndpointAutoConfiguration.class,
                    HealthContributorAutoConfiguration.class,
                    HealthEndpointAutoConfiguration.class,
                    ManagementContextAutoConfiguration.class,
                    ServletManagementContextAutoConfiguration.class
            ))
            .withConfiguration(UserConfigurations.of(
                    SecurityConfig.class,
                    GlobalExceptionHandler.class,
                    CustomErrorController.class,
                    ProdTestDeps.class
            ))
            .withPropertyValues(
                    "spring.profiles.active=prod",
                    "cors.origins=https://app.goldenhour.example",
                    "app.base-url=https://app.goldenhour.example",
                    "spring.datasource.url=jdbc:mysql://prod-db.internal:3306/lifelink?useSSL=true&requireSSL=true&serverTimezone=UTC",
                    "spring.datasource.username=lifelink_app",
                    "spring.datasource.password=Str0ngProdDbPass#2026!",
                    "JWT_SECRET=prod-test-jwt-secret-key-at-least-32-bytes-long-99887766",
                    "APP_SECRET_KEY=prod-test-app-secret-key-at-least-32-bytes-long-112233",
                    "ADMIN_TOTP_ENCRYPTION_KEY=prod-test-totp-aes256-key-at-least-32-bytes-445566",
                    "BREVO_API_KEY=test-brevo-key",
                    "MAIL_FROM_EMAIL=test@goldenhour.test",
                    "EMAIL_DAILY_BUDGET=250",
                    "EMAIL_PROVIDER=log",
                    "management.health.diskspace.enabled=false"
            );

    @Test
    void prodProfileBlocksSwaggerApiDocsAndSensitiveActuatorEndpointsWhileAllowingHealthWithoutDetails() {
        runner.run(ctx -> {
            assertThat(ctx).hasNotFailed();
            ctx.getBean(ProductionStartupGuard.class).validateProductionConfig();

            Environment env = ctx.getEnvironment();
            assertThat(env.getProperty("management.endpoints.web.exposure.include")).isEqualTo("health");
            assertThat(env.getProperty("management.endpoint.health.show-details")).isEqualTo("never");
            assertThat(env.getProperty("springdoc.api-docs.enabled")).isEqualTo("false");
            assertThat(env.getProperty("springdoc.swagger-ui.enabled")).isEqualTo("false");
            assertThat(env.getProperty("server.error.include-stacktrace")).isEqualTo("never");
            assertThat(env.getProperty("server.error.include-message")).isEqualTo("never");

            MockMvc mvc = MockMvcBuilders.webAppContextSetup(ctx)
                    .apply(springSecurity())
                    .build();

            // Health is public and does not leak details
            mvc.perform(get("/actuator/health"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("UP"))
                    .andExpect(jsonPath("$.components").doesNotExist());

            // Swagger UI and OpenAPI docs are unreachable in prod (401 unauthenticated, 403 authenticated)
            mvc.perform(get("/swagger-ui/index.html"))
                    .andExpect(status().isUnauthorized());
            mvc.perform(get("/v3/api-docs"))
                    .andExpect(status().isUnauthorized());

            JwtService jwtService = ctx.getBean(JwtService.class);
            com.lifelink.entity.User admin = com.lifelink.entity.User.builder()
                    .id(1L).email("admin@goldenhour.example").role(com.lifelink.entity.Role.ADMIN).build();
            String token = jwtService.generateAccessToken(admin);

            mvc.perform(get("/swagger-ui/index.html").header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/swagger-ui.html").header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
            mvc.perform(get("/v3/api-docs").header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());

            // Sensitive actuator endpoints are not exposed or reachable
            mvc.perform(get("/actuator/env"))
                    .andExpect(status().isUnauthorized());
            mvc.perform(get("/actuator/env").header("Authorization", "Bearer " + token))
                    .andExpect(status().isNotFound());
            mvc.perform(get("/actuator/heapdump").header("Authorization", "Bearer " + token))
                    .andExpect(status().isNotFound());
            mvc.perform(get("/actuator/info").header("Authorization", "Bearer " + token))
                    .andExpect(status().isNotFound());
        });
    }
}
