package com.lifelink.security;

import com.lifelink.exception.GlobalExceptionHandler;
import com.lifelink.config.SecurityConfig;
import com.lifelink.controller.CustomErrorController;
import com.lifelink.controller.HospitalController;
import com.lifelink.entity.Role;
import com.lifelink.entity.User;
import com.lifelink.repository.HospitalRepository;
import com.lifelink.service.AdminService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = {HospitalController.class, CustomErrorController.class})
@Import({SecurityConfig.class, JwtAuthFilter.class, JwtService.class, GlobalExceptionHandler.class})
@TestPropertySource(properties = {
        "jwt.secret=a-very-long-and-secure-secret-key-of-at-least-256-bits-for-testing",
        "jwt.expiration=3600000",
        "jwt.refresh-expiration=7200000",
        "cors.origins=http://localhost:5173",
        "spring.profiles.active=dev"
})
class SecurityEndpointTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtService jwtService;

    @MockBean
    private HospitalRepository hospitalRepository;

    @MockBean
    private com.lifelink.repository.BloodRequestRepository bloodRequestRepository;

    @MockBean
    private com.lifelink.repository.HospitalStaffMemberRepository staffMemberRepository;

    @MockBean
    private AdminService adminService;

    private String requesterToken;
    private String donorToken;

    @BeforeEach
    void setUp() {
        User requester = User.builder()
                .id(1L)
                .email("hospital@test.org")
                .role(Role.REQUESTER)
                .build();
        requesterToken = jwtService.generateAccessToken(requester);

        User donor = User.builder()
                .id(2L)
                .email("donor@test.org")
                .role(Role.DONOR)
                .build();
        donorToken = jwtService.generateAccessToken(donor);
    }

    @Test
    void noToken_protectedEndpoint_returns401Json() throws Exception {
        mockMvc.perform(get("/api/v1/hospitals/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"))
                .andExpect(jsonPath("$.message").value("Authentication required. Please sign in."));
    }

    @Test
    void donorToken_hospitalEndpoint_returns403Json() throws Exception {
        mockMvc.perform(get("/api/v1/hospitals/me")
                        .header("Authorization", "Bearer " + donorToken))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"))
                .andExpect(jsonPath("$.message").value("You do not have permission to access this resource."));
    }

    @Test
    void validToken_unknownPath_returns404Json() throws Exception {
        mockMvc.perform(get("/api/v1/nonexistent-endpoint")
                        .header("Authorization", "Bearer " + requesterToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }

    @Test
    void directErrorDispatch_returns404Json() throws Exception {
        mockMvc.perform(get("/error"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("NOT_FOUND"));
    }
}
