package com.lifelink;

import com.lifelink.chat.ChatController;
import com.lifelink.controller.*;
import com.lifelink.entity.Role;
import com.lifelink.entity.User;
import com.lifelink.repository.*;
import com.lifelink.security.JwtService;
import com.lifelink.service.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.actuate.health.HealthComponent;
import org.springframework.boot.actuate.health.HealthEndpoint;
import org.springframework.boot.actuate.health.Status;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Guard Test: Loads the entire un-mocked application context, asserts all major beans
 * (controllers, services, repositories) are successfully wired, and verifies actuator health
 * and Jaanu chat endpoints across every role.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ContextSmokeTest {

    // Controllers
    @Autowired private AuthController authController;
    @Autowired private AdminController adminController;
    @Autowired private DonorController donorController;
    @Autowired private HospitalController hospitalController;
    @Autowired private RequestController requestController;
    @Autowired private ChatController chatController;

    // Services
    @Autowired private AuthService authService;
    @Autowired private AdminService adminService;
    @Autowired private AcceptService acceptService;
    @Autowired private PasswordResetService passwordResetService;
    @Autowired private RequestService requestService;

    // Repositories
    @Autowired private UserRepository userRepository;
    @Autowired private HospitalRepository hospitalRepository;
    @Autowired private DonorProfileRepository donorProfileRepository;
    @Autowired private BloodRequestRepository bloodRequestRepository;

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtService jwtService;
    @Autowired private PasswordEncoder passwordEncoder;

    // Actuator
    @Autowired(required = false)
    private HealthEndpoint healthEndpoint;

    @Test
    @DisplayName("Context loads all controllers, services, and repositories cleanly")
    void contextLoadsAllBeans() {
        assertNotNull(authController, "AuthController bean must instantiate");
        assertNotNull(adminController, "AdminController bean must instantiate");
        assertNotNull(donorController, "DonorController bean must instantiate");
        assertNotNull(hospitalController, "HospitalController bean must instantiate");
        assertNotNull(requestController, "RequestController bean must instantiate");
        assertNotNull(chatController, "ChatController bean must instantiate");

        assertNotNull(authService, "AuthService bean must instantiate");
        assertNotNull(adminService, "AdminService bean must instantiate");
        assertNotNull(acceptService, "AcceptService bean must instantiate");
        assertNotNull(passwordResetService, "PasswordResetService bean must instantiate");
        assertNotNull(requestService, "RequestService bean must instantiate");

        assertNotNull(userRepository, "UserRepository bean must instantiate");
        assertNotNull(hospitalRepository, "HospitalRepository bean must instantiate");
        assertNotNull(donorProfileRepository, "DonorProfileRepository bean must instantiate");
        assertNotNull(bloodRequestRepository, "BloodRequestRepository bean must instantiate");
    }

    @Test
    @DisplayName("Actuator health endpoint reports UP status")
    void actuatorHealthReportsUp() {
        if (healthEndpoint != null) {
            HealthComponent health = healthEndpoint.health();
            assertNotNull(health);
            assertEquals(Status.UP, health.getStatus(), "Application actuator health must be UP in test profile");
        }
    }

    @Test
    @Transactional
    @DisplayName("POST /api/v1/chat works for every role and rejects unauthenticated requests")
    void chatEndpointAccessibleByAllRolesAndProtectedWithoutToken() throws Exception {
        // Without token -> 401
        mockMvc.perform(post("/api/v1/chat")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"What is GoldenHour?\"}"))
            .andExpect(status().isUnauthorized());

        // Public /faq returns 200
        mockMvc.perform(get("/api/v1/faq"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].question").exists())
            .andExpect(jsonPath("$[0].answer_te").doesNotExist());

        String suffix = UUID.randomUUID().toString().substring(0, 8);
        String passHash = passwordEncoder.encode("Password@123");

        for (Role role : List.of(Role.DONOR, Role.REQUESTER, Role.ADMIN)) {
            User user = userRepository.save(User.builder()
                .email("smoke-" + role.name().toLowerCase() + "-" + suffix + "@gmail.com")
                .phone("9" + String.format("%09d", Math.abs((suffix + role.name()).hashCode()) % 1000000000))
                .passwordHash(passHash)
                .role(role)
                .enabled(true)
                .emailVerified(true)
                .build());
            String token = jwtService.generateAccessToken(user);

            mockMvc.perform(post("/api/v1/chat")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"message\":\"What is GoldenHour?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").isNotEmpty())
                .andExpect(jsonPath("$.source").value("faq"))
                .andExpect(jsonPath("$.lang").doesNotExist());

            if (role == Role.ADMIN) {
                mockMvc.perform(get("/api/v1/admin/chat/health")
                        .header("Authorization", "Bearer " + token))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.aiEnabled").isBoolean());
            } else {
                mockMvc.perform(get("/api/v1/admin/chat/health")
                        .header("Authorization", "Bearer " + token))
                    .andExpect(status().isForbidden());
            }
        }
    }
}
