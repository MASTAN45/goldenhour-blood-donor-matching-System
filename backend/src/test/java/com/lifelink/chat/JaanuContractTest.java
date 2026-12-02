package com.lifelink.chat;

import com.lifelink.entity.*;
import com.lifelink.repository.*;
import com.lifelink.security.JwtService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Contract & end-to-end verification tests for Jaanu (Prompt 6B).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class JaanuContractTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private FaqEngine faqEngine;
    @Autowired private JwtService jwtService;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private UserRepository userRepo;
    @Autowired private DonorProfileRepository donorRepo;
    @Autowired private HospitalRepository hospitalRepo;
    @Autowired private BloodRequestRepository requestRepo;
    @Autowired private EmailOutboxRepository outboxRepo;

    @Test
    @DisplayName("No Telugu script characters or answer_te remain in backend source or resources")
    void noTeluguRemainsInBackendSourceAndResources() throws Exception {
        Pattern teluguScript = Pattern.compile("[\\u0C00-\\u0C7F]");
        Path mainRoot = Paths.get("src/main");
        assertTrue(Files.exists(mainRoot), "src/main must exist from backend working dir");

        try (Stream<Path> walk = Files.walk(mainRoot)) {
            List<String> violations = walk
                .filter(Files::isRegularFile)
                .filter(p -> p.toString().endsWith(".java") || p.toString().endsWith(".json") || p.toString().endsWith(".properties"))
                .filter(p -> {
                    try {
                        String content = Files.readString(p);
                        return teluguScript.matcher(content).find() || content.contains("answer_te");
                    } catch (Exception e) {
                        return false;
                    }
                })
                .map(Path::toString)
                .toList();

            assertEquals(List.of(), violations, "Found leftover Telugu script or answer_te in: " + violations);
        }
    }

    @Test
    @DisplayName("FAQ entries load cleanly with valid internal route links and no Telugu")
    void faqEntriesContract() {
        List<ChatDtos.FaqEntry> all = faqEngine.getAllEntries();
        assertEquals(50, all.size(), "Expected 50 FAQ entries in faq.json");
        for (ChatDtos.FaqEntry e : all) {
            assertNotNull(e.id());
            assertNotNull(e.question());
            assertNotNull(e.answer());
            assertFalse(e.answer().isBlank());
            assertFalse(e.answer().contains("!"), "FAQ answer should avoid exclamation marks: " + e.id());
            if (e.links() != null) {
                for (ChatDtos.FaqLink l : e.links()) {
                    assertTrue(l.url().startsWith("/"), "FAQ link must start with /: " + l.url());
                }
            }
        }
    }

    @Test
    @Transactional
    @DisplayName("Donor, Hospital, and Admin roles receive accurate real-data answers and safe emergency/fallback replies")
    void allRolesAndSafetyFlowsWorkEndToEnd() throws Exception {
        String s = UUID.randomUUID().toString().substring(0, 6);
        String pass = passwordEncoder.encode("Password@123");

        // 1. Donor with cooldown & missing health declaration
        User donorUser = userRepo.save(User.builder()
            .email("jdonor-" + s + "@gmail.com").phone("911111" + s.substring(0, 4))
            .passwordHash(pass).role(Role.DONOR).enabled(true).emailVerified(false)
            .emailAlertsEnabled(true).build());
        donorRepo.save(DonorProfile.builder()
            .user(donorUser).fullName("Asha Donor").dateOfBirth(LocalDate.of(1996, 4, 10))
            .gender(Gender.FEMALE).bloodGroup(BloodGroup.O_POSITIVE).weightKg(58.0)
            .lastDonationDate(LocalDate.now().minusDays(20))
            .available(true).healthDeclarationOk(false).locationConsent(false)
            .totalDonations(2).totalUnitsDonated(2).reliabilityScore(96).noShowCount(0).build());
        String donorToken = jwtService.generateAccessToken(donorUser);

        // Emergency (medical)
        mockMvc.perform(post("/api/v1/chat")
                .header("Authorization", "Bearer " + donorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"I have severe chest pain\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.source").value("emergency"))
            .andExpect(jsonPath("$.reply", containsString("112")));

        // Emergency (self-harm)
        mockMvc.perform(post("/api/v1/chat")
                .header("Authorization", "Bearer " + donorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"I am thinking about suicide\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.source").value("emergency"))
            .andExpect(jsonPath("$.reply", containsString("helpline")));

        // Donor: when can I donate next (120d for female)
        mockMvc.perform(post("/api/v1/chat")
                .header("Authorization", "Bearer " + donorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"When can I donate next?\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.source").value("personal"))
            .andExpect(jsonPath("$.reply", containsString("120 days")));

        // Donor: why am I not getting alerts (mentions email verified / location / health / cooldown)
        mockMvc.perform(post("/api/v1/chat")
                .header("Authorization", "Bearer " + donorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"Why am I not getting alerts?\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.source").value("personal"))
            .andExpect(jsonPath("$.reply", containsString("not verified")))
            .andExpect(jsonPath("$.reply", containsString("cooldown")));

        // Donor: how many donations (link /donor/history)
        mockMvc.perform(post("/api/v1/chat")
                .header("Authorization", "Bearer " + donorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"How many donations have I made?\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.source").value("personal"))
            .andExpect(jsonPath("$.reply", containsString("2 donation")))
            .andExpect(jsonPath("$.actions[0].route").value("/donor/history"));

        // Donor: reliability score
        mockMvc.perform(post("/api/v1/chat")
                .header("Authorization", "Bearer " + donorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"What is my reliability score?\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.source").value("personal"))
            .andExpect(jsonPath("$.reply", containsString("96 out of 100")));

        // 2. Hospital with rejected profile & open request
        User hospUser = userRepo.save(User.builder()
            .email("jhosp-" + s + "@gmail.com").phone("922222" + s.substring(0, 4))
            .passwordHash(pass).role(Role.REQUESTER).enabled(true).emailVerified(true).build());
        Hospital hosp = hospitalRepo.save(Hospital.builder()
            .user(hospUser).name("Grace Hospital").type(HospitalType.PRIVATE)
            .registrationNo("REG-" + s).address("Main Rd").city("Ongole")
            .latitude(15.5).longitude(80.05).phone("922222" + s.substring(0, 4))
            .verified(false).rejectionReason("License image blurry").build());
        requestRepo.save(BloodRequest.builder()
            .hospital(hosp).requester(hospUser).patientNameMasked("P***")
            .bloodGroupNeeded(BloodGroup.A_POSITIVE).unitsNeeded(3).unitsAccepted(1)
            .urgency(Urgency.URGENT).latitude(15.5).longitude(80.05)
            .status(RequestStatus.PARTIALLY_FILLED).expiresAt(LocalDateTime.now().plusHours(12)).build());
        String hospToken = jwtService.generateAccessToken(hospUser);

        mockMvc.perform(post("/api/v1/chat")
                .header("Authorization", "Bearer " + hospToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"Is my hospital approved?\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.source").value("personal"))
            .andExpect(jsonPath("$.reply", containsString("License image blurry")));

        mockMvc.perform(post("/api/v1/chat")
                .header("Authorization", "Bearer " + hospToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"How many donors accepted my request?\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.source").value("personal"))
            .andExpect(jsonPath("$.reply", containsString("1 of 3 unit(s) accepted")));

        mockMvc.perform(post("/api/v1/chat")
                .header("Authorization", "Bearer " + hospToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"How long until my request expires?\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.source").value("personal"))
            .andExpect(jsonPath("$.reply", containsString("expires in about")));

        mockMvc.perform(post("/api/v1/chat")
                .header("Authorization", "Bearer " + hospToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"How do I post a blood request?\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.source").value("faq"));

        // 3. Admin user + outbox summary + budget + health + stats
        User adminUser = userRepo.save(User.builder()
            .email("jadmin-" + s + "@gmail.com").phone("933333" + s.substring(0, 4))
            .passwordHash(pass).role(Role.ADMIN).enabled(true).emailVerified(true).build());
        outboxRepo.save(EmailOutbox.builder()
            .user(donorUser).emailType(EmailType.DONOR_WELCOME)
            .status(EmailStatus.FAILED).lastError("Simulated SMTP timeout").build());
        String adminToken = jwtService.generateAccessToken(adminUser);

        mockMvc.perform(post("/api/v1/chat")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"How many hospitals are pending?\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.source").value("personal"))
            .andExpect(jsonPath("$.reply", containsString("pending verification")));

        mockMvc.perform(post("/api/v1/chat")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"Why did an email fail?\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.source").value("personal"))
            .andExpect(jsonPath("$.reply", containsString("Simulated SMTP timeout")));

        mockMvc.perform(post("/api/v1/chat")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"What is today's email budget?\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.source").value("personal"))
            .andExpect(jsonPath("$.reply", containsString("daily limit")));

        // Admin endpoints must succeed with 200 for ADMIN (validating hasRole('ADMIN'))
        mockMvc.perform(get("/api/v1/admin/chat/health").header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.dailyCap").value(900));
        mockMvc.perform(get("/api/v1/admin/chat/stats").header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.unansweredCount").isNumber());
        mockMvc.perform(get("/api/v1/admin/chat/unanswered").header("Authorization", "Bearer " + adminToken))
            .andExpect(status().isOk());

        // Fallback & unanswered logging
        mockMvc.perform(post("/api/v1/chat")
                .header("Authorization", "Bearer " + donorToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"zxqwert unknown query\"}"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.source").value("fallback"))
            .andExpect(jsonPath("$.suggestions", hasSize(greaterThan(0))));
    }

    @Test
    @DisplayName("Jaanu name FAQ matches all target phrases without Gemini and old text is absent")
    void jaanuNameFaqMatchesAllPhrasesAndOldTextIsGone() throws Exception {
        String expectedFull = "Jaanu comes from 'Jaan', which means 'life' in Hindi, and 'Jaanu' is an affectionate way of saying 'my dear'. Every blood donation gives someone a chance at life, so it felt right to name the friendly heart of GoldenHour after it. I'm here to guide you with warmth and care.";
        String expectedShort = "Jaanu comes from 'Jaan', meaning 'life'. Donating blood is all about giving life, so I'm the caring heart of GoldenHour, here whenever you need me.";

        // Old text must not exist anywhere in backend src/main
        try (Stream<Path> walk = Files.walk(Paths.get("src/main"))) {
            List<String> stale = walk.filter(Files::isRegularFile)
                    .filter(p -> {
                        try {
                            return Files.readString(p).toLowerCase().contains("dear one");
                        } catch (Exception e) {
                            return false;
                        }
                    })
                    .map(Path::toString)
                    .toList();
            assertEquals(List.of(), stale, "Old Jaanu text ('dear one') must not exist in backend/src/main");
        }

        String s = UUID.randomUUID().toString().substring(0, 6);
        User donor = userRepo.save(User.builder()
                .email("jname-" + s + "@gmail.com").phone("955555" + s.substring(0, 4))
                .passwordHash(passwordEncoder.encode("Password@123"))
                .role(Role.DONOR).enabled(true).emailVerified(true).build());
        String token = jwtService.generateAccessToken(donor);

        for (String phrase : List.of(
                "why is it called jaanu",
                "why jaanu",
                "jaanu meaning",
                "jaanu name meaning",
                "what does jaanu mean")) {
            mockMvc.perform(post("/api/v1/chat")
                            .header("Authorization", "Bearer " + token)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content("{\"message\":\"" + phrase + "\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.source").value("faq"))
                    .andExpect(jsonPath("$.faq_id").value("about-2"))
                    .andExpect(jsonPath("$.reply").value(expectedFull))
                    .andExpect(jsonPath("$.answer_short").value(expectedShort));
        }

        // Ensure "What is Jaanu?" still hits about-1 cleanly rather than being hijacked by about-2
        mockMvc.perform(post("/api/v1/chat")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"What is Jaanu?\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.source").value("faq"))
                .andExpect(jsonPath("$.faq_id").value("about-1"));
    }

    @Test
    @Transactional
    @DisplayName("Chat rate limiting returns HTTP 429 on excess messages per minute")
    void chatRateLimitReturns429() throws Exception {
        String s = UUID.randomUUID().toString().substring(0, 6);
        User rateUser = userRepo.save(User.builder()
            .email("jrate-" + s + "@gmail.com").phone("944444" + s.substring(0, 4))
            .passwordHash(passwordEncoder.encode("Password@123"))
            .role(Role.ADMIN).enabled(true).emailVerified(true).build());
        String token = jwtService.generateAccessToken(rateUser);

        for (int i = 0; i < 20; i++) {
            mockMvc.perform(post("/api/v1/chat")
                    .header("Authorization", "Bearer " + token)
                    .contentType(MediaType.APPLICATION_JSON)
                    .content("{\"message\":\"What is Jaanu?\"}"))
                .andExpect(status().isOk());
        }

        mockMvc.perform(post("/api/v1/chat")
                .header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"message\":\"What is Jaanu?\"}"))
            .andExpect(status().isTooManyRequests())
            .andExpect(jsonPath("$.source").value("rate_limited"))
            .andExpect(jsonPath("$.reply", containsString("too quickly")));
    }
}
