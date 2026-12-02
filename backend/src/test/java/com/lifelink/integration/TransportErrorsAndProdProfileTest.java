package com.lifelink.integration;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import({IntegrationTestConfig.class, TransportErrorsAndProdProfileTest.FaultyControllerConfig.class})
public class TransportErrorsAndProdProfileTest {

    @Autowired
    private MockMvc mvc;

    @TestConfiguration
    static class FaultyControllerConfig {
        @RestController
        static class FaultyTestController {
            @PreAuthorize("permitAll()")
            @GetMapping("/api/v1/auth/test-boom")
            public String boom() {
                throw new IllegalStateException("SELECT * FROM users WHERE jwt_secret='leaked' at C:\\secrets\\priv.pem");
            }
        }
    }

    @Test
    void unhandledExceptionReturnsGeneric500ApiErrorWithCorrelationIdAndNoStackOrSql() throws Exception {
        String body = mvc.perform(get("/api/v1/auth/test-boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(jsonPath("$.details.correlationId").exists())
                .andReturn().getResponse().getContentAsString();

        org.assertj.core.api.Assertions.assertThat(body)
                .doesNotContain("at com.")
                .doesNotContain("Exception")
                .doesNotContain("IllegalStateException")
                .doesNotContain("SELECT *")
                .doesNotContain("priv.pem");
    }

    @Test
    void corsPreflightRejectsUnlistedOriginAndAllowsListedWithoutCredentials() throws Exception {
        mvc.perform(options("/api/v1/auth/login")
                        .header("Origin", "https://evil-attacker.example")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isForbidden())
                .andExpect(header().doesNotExist("Access-Control-Allow-Origin"));

        mvc.perform(options("/api/v1/auth/login")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "POST"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"))
                .andExpect(header().doesNotExist("Access-Control-Allow-Credentials"));
    }

    @Test
    void apiSecurityHeadersAreSetOnResponses() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("Referrer-Policy", "strict-origin-when-cross-origin"))
                .andExpect(header().string("Strict-Transport-Security", containsString("max-age=31536000")))
                .andExpect(header().string("Permissions-Policy", containsString("geolocation=(self)")))
                .andExpect(header().string("Content-Security-Policy", containsString("upgrade-insecure-requests")))
                .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")));
    }
}
