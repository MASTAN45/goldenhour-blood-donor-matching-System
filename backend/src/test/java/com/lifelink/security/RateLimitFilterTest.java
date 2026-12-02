package com.lifelink.security;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class RateLimitFilterTest {
    @Autowired
    private MockMvc mvc;

    @Test
    void loginRateLimitPerIp() throws Exception {
        String body = "{\"email\":\"test@example.com\",\"password\":\"wrong\"}";
        for (int i = 0; i < 10; i++) {
            mvc.perform(post("/api/v1/auth/login")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body))
                    .andExpect(status().is4xxClientError());
        }
        mvc.perform(post("/api/v1/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.error").value("TOO_MANY_REQUESTS"));
    }

    @Test
    void registerRateLimitPerIp() throws Exception {
        String body = "{\"email\":\"new@example.com\",\"password\":\"Pass123!\",\"phone\":\"+919999999999\",\"fullName\":\"Test\",\"dateOfBirth\":\"2000-01-01\",\"gender\":\"MALE\",\"weightKg\":70,\"bloodGroup\":\"O_POSITIVE\",\"healthDeclarationOk\":true,\"latitude\":15.5,\"longitude\":80.0}";
        for (int i = 0; i < 5; i++) {
            mvc.perform(post("/api/v1/auth/register/donor")
                    .contentType(MediaType.APPLICATION_JSON)
                    .content(body))
                    .andExpect(status().is4xxClientError());
        }
        mvc.perform(post("/api/v1/auth/register/donor")
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void geoRateLimitPerIp() throws Exception {
        for (int i = 0; i < 20; i++) {
            mvc.perform(get("/api/v1/geo/search?q=Delhi"))
                    .andExpect(status().isOk());
        }
        mvc.perform(get("/api/v1/geo/search?q=Delhi"))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"));
    }
}