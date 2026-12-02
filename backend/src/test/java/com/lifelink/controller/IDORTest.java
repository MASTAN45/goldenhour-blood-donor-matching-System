package com.lifelink.controller;

import com.lifelink.entity.User;
import com.lifelink.repository.UserRepository;
import com.lifelink.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class IDORTest {
    @Autowired private MockMvc mvc;
    @Autowired private JwtService jwtService;
    @Autowired private UserRepository users;

    @Test
    void donorCannotAccessHospitalEndpoints() throws Exception {
        User donor = users.findAll().stream()
                .filter(u -> u.getRole().name().equals("DONOR")).findFirst().orElse(null);
        if (donor == null) return;
        
        String token = jwtService.generateAccessToken(donor);
        
        mvc.perform(get("/api/v1/hospitals/me")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
        
        mvc.perform(get("/api/v1/requests/mine")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void hospitalCannotAccessDonorEndpoints() throws Exception {
        User hospital = users.findAll().stream()
                .filter(u -> u.getRole().name().equals("REQUESTER")).findFirst().orElse(null);
        if (hospital == null) return;
        
        String token = jwtService.generateAccessToken(hospital);
        
        mvc.perform(get("/api/v1/donors/me")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }

    @Test
    void nonAdminCannotAccessAdminEndpoints() throws Exception {
        User donor = users.findAll().stream()
                .filter(u -> u.getRole().name().equals("DONOR")).findFirst().orElse(null);
        if (donor == null) return;
        
        String token = jwtService.generateAccessToken(donor);
        
        mvc.perform(get("/api/v1/admin/hospitals")
                .header("Authorization", "Bearer " + token))
                .andExpect(status().isForbidden());
    }
}