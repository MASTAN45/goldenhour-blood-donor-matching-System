package com.lifelink.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.entity.RefreshToken;
import com.lifelink.entity.Role;
import com.lifelink.entity.User;
import com.lifelink.realtime.StompAuthInterceptor;
import com.lifelink.repository.RefreshTokenRepository;
import com.lifelink.repository.UserRepository;
import com.lifelink.security.JwtService;
import com.lifelink.security.LoginThrottleService;
import com.lifelink.security.RefreshTokenService;
import io.jsonwebtoken.Jwts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

public class AuthTokenAndThrottleIntegrationTest extends AbstractIntegrationTest {

    @Autowired private ObjectMapper json;
    @Autowired private UserRepository users;
    @Autowired private RefreshTokenRepository refreshTokenRepo;
    @Autowired private JwtService jwtService;
    @Autowired private LoginThrottleService throttleService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private StompAuthInterceptor stompInterceptor;
    @Autowired private JdbcTemplate jdbc;

    @BeforeEach
    void resetThrottle() {
        throttleService.clearAll();
    }

    @Test
    void refreshTokenIsStoredHashedRotatedAndTriggersFamilyRevocationOnReuse() throws Exception {
        Map<String, Object> donorReq = testData.donorRequest(testData.uniqueEmail(), testData.uniquePhone());
        String regResp = mvc.perform(post("/api/v1/auth/register/donor")
                        .contentType("application/json")
                        .content(json.writeValueAsString(donorReq)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();

        Map<?, ?> auth1 = json.readValue(regResp, Map.class);
        String rt1 = (String) auth1.get("refreshToken");
        String access1 = (String) auth1.get("accessToken");
        long userId = ((Number) auth1.get("userId")).longValue();

        // Access token expiry is within 15 to 30 minutes and header uses HS256
        assertThat(jwtService.accessExpiryMs()).isBetween(15L * 60_000L, 30L * 60_000L);
        String headerJson = new String(Base64.getUrlDecoder().decode(access1.split("\\.")[0]), StandardCharsets.UTF_8);
        assertThat(headerJson).contains("HS256");

        // DB stores SHA-256 hash, never plaintext token
        String expectedHash1 = RefreshTokenService.hashToken(rt1);
        List<Map<String, Object>> rows = jdbc.queryForList("SELECT token_hash, family_id FROM refresh_tokens WHERE user_id = ?", userId);
        assertThat(rows).hasSize(1);
        assertThat(rows.get(0).get("token_hash")).isEqualTo(expectedHash1);
        assertThat((String) rows.get(0).get("token_hash")).isNotEqualTo(rt1);
        String familyId = (String) rows.get(0).get("family_id");

        // First refresh rotates token cleanly
        String refreshResp = mvc.perform(post("/api/v1/auth/refresh")
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("refreshToken", rt1))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();

        Map<?, ?> auth2 = json.readValue(refreshResp, Map.class);
        String rt2 = (String) auth2.get("refreshToken");
        assertThat(rt2).isNotBlank().isNotEqualTo(rt1);

        // Reuse attack with old rt1 -> 401 AND revokes entire family (so rt2 also stops working!)
        mvc.perform(post("/api/v1/auth/refresh")
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("refreshToken", rt1))))
                .andExpect(status().isUnauthorized());

        List<RefreshToken> familyTokens = refreshTokenRepo.findByFamilyId(familyId);
        assertThat(familyTokens).isNotEmpty();
        assertThat(familyTokens).allMatch(t -> t.getRevokedAt() != null);

        // Subsequent use of valid-looking rt2 now also fails with 401
        mvc.perform(post("/api/v1/auth/refresh")
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("refreshToken", rt2))))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void jwtRejectsUnsignedOrTamperedTokens() throws Exception {
        String unsigned = Jwts.builder().subject("1").claim("role", "ADMIN").compact();
        assertThatThrownBy(() -> jwtService.parse(unsigned)).isInstanceOf(Exception.class);
        assertThatThrownBy(() -> jwtService.parse("invalid.jwt.token")).isInstanceOf(Exception.class);
    }

    @Test
    void unauthenticatedSendVerificationReturns401Not500() throws Exception {
        mvc.perform(post("/api/v1/auth/email/send-verification"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void repeatedLoginFailuresTriggerProgressiveSlowdownWithRetryAfterAndStricterAdminLimit() throws Exception {
        String adminEmail = "secadmin." + System.currentTimeMillis() + "@goldenhour.org";
        users.save(User.builder()
                .email(adminEmail)
                .phone(testData.uniquePhone())
                .passwordHash(passwordEncoder.encode("AdminPass123!"))
                .role(Role.ADMIN)
                .enabled(true)
                .build());

        // Admin gets 2 free failures, 3rd failure initiates progressive cooldown -> 4th hit returns 429
        for (int i = 0; i < 3; i++) {
            mvc.perform(post("/api/v1/auth/login")
                            .contentType("application/json")
                            .content(json.writeValueAsString(Map.of("email", adminEmail, "password", "Wrong123!"))))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.message").value("Invalid email or password"));
        }

        mvc.perform(post("/api/v1/auth/login")
                        .contentType("application/json")
                        .content(json.writeValueAsString(Map.of("email", adminEmail, "password", "AdminPass123!"))))
                .andExpect(status().isTooManyRequests())
                .andExpect(header().exists("Retry-After"))
                .andExpect(jsonPath("$.code").value("TOO_MANY_REQUESTS"));
    }

    @Test
    void stompAuthInterceptorRequiresValidBearerJwtOnConnectAndPrivateUserQueueOnly() {
        User donor = User.builder().id(99L).email("ws@gmail.com").role(Role.DONOR).build();
        String jwt = jwtService.generateAccessToken(donor);

        StompHeaderAccessor missing = StompHeaderAccessor.create(StompCommand.CONNECT);
        Message<?> missingMsg = MessageBuilder.createMessage(new byte[0], missing.getMessageHeaders());
        assertThatThrownBy(() -> stompInterceptor.preSend(missingMsg, null))
                .isInstanceOf(MessagingException.class);

        StompHeaderAccessor invalid = StompHeaderAccessor.create(StompCommand.CONNECT);
        invalid.addNativeHeader("Authorization", "Bearer bad.token.value");
        Message<?> invalidMsg = MessageBuilder.createMessage(new byte[0], invalid.getMessageHeaders());
        assertThatThrownBy(() -> stompInterceptor.preSend(invalidMsg, null))
                .isInstanceOf(MessagingException.class);

        StompHeaderAccessor valid = StompHeaderAccessor.create(StompCommand.CONNECT);
        valid.setLeaveMutable(true);
        valid.addNativeHeader("Authorization", "Bearer " + jwt);
        Message<?> validMsg = MessageBuilder.createMessage(new byte[0], valid.getMessageHeaders());
        stompInterceptor.preSend(validMsg, null);
        assertThat(valid.getUser()).isNotNull();
        assertThat(valid.getUser().getName()).isEqualTo("99");

        StompHeaderAccessor subTopic = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        subTopic.setDestination("/topic/all-donors");
        Message<?> topicMsg = MessageBuilder.createMessage(new byte[0], subTopic.getMessageHeaders());
        assertThatThrownBy(() -> stompInterceptor.preSend(topicMsg, null))
                .isInstanceOf(MessagingException.class);
    }
}
