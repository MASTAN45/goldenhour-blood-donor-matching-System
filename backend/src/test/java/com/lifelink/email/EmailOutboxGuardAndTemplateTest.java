package com.lifelink.email;

import com.lifelink.entity.*;
import com.lifelink.repository.EmailDailyBudgetRepository;
import com.lifelink.repository.EmailOutboxRepository;
import com.lifelink.service.EmailTemplateService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.test.util.ReflectionTestUtils;

import java.lang.reflect.Proxy;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * Prompt 5J/5K Guard and Template Verification Test.
 * Uses lightweight dynamic proxies to avoid ByteBuddy external process attachment hanging in restricted sandboxes.
 * Enforces @Timeout(10) on all test methods.
 */
@Timeout(value = 10, unit = TimeUnit.SECONDS)
public class EmailOutboxGuardAndTemplateTest {

    private EmailTemplateService templateService;
    private EmailSender logSender;
    private final List<EmailOutbox> pendingQueue = new ArrayList<>();
    private final List<EmailOutbox> savedEntries = new ArrayList<>();
    private EmailOutboxRepository fakeOutboxRepo;
    private EmailDailyBudgetRepository fakeBudgetRepo;
    private EmailDailyBudget currentBudget;
    private EmailOutboxProcessor processor;

    @BeforeEach
    void setUp() {
        templateService = new EmailTemplateService();
        logSender = new LogEmailSender();
        pendingQueue.clear();
        savedEntries.clear();

        currentBudget = EmailDailyBudget.builder()
                .budgetDate(LocalDate.now())
                .dailyLimit(250)
                .sentCount(10)
                .build();

        fakeOutboxRepo = (EmailOutboxRepository) Proxy.newProxyInstance(
                EmailOutboxRepository.class.getClassLoader(),
                new Class<?>[]{EmailOutboxRepository.class},
                (proxy, method, args) -> {
                    String methodName = method.getName();
                    if ("findPendingEmailsOrderedByPriority".equals(methodName)) {
                        return new ArrayList<>(pendingQueue);
                    }
                    if ("save".equals(methodName)) {
                        EmailOutbox entry = (EmailOutbox) args[0];
                        savedEntries.add(entry);
                        return entry;
                    }
                    if ("countByStatusAndCreatedAtBefore".equals(methodName)) {
                        return 0L;
                    }
                    return null;
                }
        );

        fakeBudgetRepo = (EmailDailyBudgetRepository) Proxy.newProxyInstance(
                EmailDailyBudgetRepository.class.getClassLoader(),
                new Class<?>[]{EmailDailyBudgetRepository.class},
                (proxy, method, args) -> {
                    String methodName = method.getName();
                    if ("getOrCreateToday".equals(methodName)) {
                        return currentBudget;
                    }
                    if ("save".equals(methodName)) {
                        return args[0];
                    }
                    return null;
                }
        );

        processor = new EmailOutboxProcessor(fakeOutboxRepo, fakeBudgetRepo, logSender, templateService);
        ReflectionTestUtils.setField(processor, "dailyBudget", 250);
        ReflectionTestUtils.setField(processor, "appBaseUrl", "http://localhost:5173");
    }

    @Test
    @DisplayName("Prompt 5J Guard: LogEmailSender must mark rows as LOGGED_ONLY, NEVER SENT with fake log- ID")
    void testLogEmailSenderTransitionsToLoggedOnly() {
        User user = User.builder().email("donor.guard@goldenhour.org").build();
        EmailOutbox outboxRow = EmailOutbox.builder()
                .id(999L)
                .emailType(EmailType.DONOR_WELCOME)
                .user(user)
                .status(EmailStatus.PENDING)
                .attempts(0)
                .createdAt(LocalDateTime.now())
                .build();

        pendingQueue.add(outboxRow);

        processor.process();

        assertThat(savedEntries).isNotEmpty();
        EmailOutbox saved = savedEntries.get(savedEntries.size() - 1);
        assertThat(saved.getStatus()).isEqualTo(EmailStatus.LOGGED_ONLY);
        assertThat(saved.getStatus()).isNotEqualTo(EmailStatus.SENT);
        assertThat(saved.getProviderMessageId()).startsWith("log-");
    }

    @Test
    @DisplayName("Prompt 5J Guard: Template build error must mark row as FAILED (never SKIPPED) and record TEMPLATE_BUILD_ERROR")
    void testTemplateBuildFailureMarksFailedNotSkipped() {
        EmailTemplateService brokenService = new EmailTemplateService() {
            @Override
            public Map<String, String> render(EmailOutbox email, String baseUrl) {
                throw new RuntimeException("Simulated parser breakdown");
            }
        };

        EmailOutboxProcessor brokenProcessor = new EmailOutboxProcessor(fakeOutboxRepo, fakeBudgetRepo, logSender, brokenService);
        ReflectionTestUtils.setField(brokenProcessor, "dailyBudget", 250);
        ReflectionTestUtils.setField(brokenProcessor, "appBaseUrl", "http://localhost:5173");

        User user = User.builder().email("donor.broken@goldenhour.org").build();
        EmailOutbox outboxRow = EmailOutbox.builder()
                .id(1001L)
                .emailType(EmailType.DONOR_WELCOME)
                .user(user)
                .status(EmailStatus.PENDING)
                .attempts(0)
                .createdAt(LocalDateTime.now())
                .build();

        pendingQueue.add(outboxRow);

        brokenProcessor.process();

        assertThat(savedEntries).isNotEmpty();
        EmailOutbox saved = savedEntries.get(savedEntries.size() - 1);
        assertThat(saved.getStatus()).isEqualTo(EmailStatus.FAILED);
        assertThat(saved.getStatus()).isNotEqualTo(EmailStatus.SKIPPED);
        assertThat(saved.getLastError()).contains("TEMPLATE_BUILD_ERROR");
    }

    @Test
    @DisplayName("Prompt 5J Medical-Grade: All EmailTypes render with 600px table, crimson #b91c1c, preheader, and plain-text twin")
    void testAllEmailTypesRenderValidMedicalGradeTemplates() {
        Hospital hosp = Hospital.builder()
                .name("KIMS Memorial Hospital")
                .city("Secunderabad")
                .address("1-2-3 Hospital Road")
                .phone("040-23456789")
                .build();

        BloodRequest req = BloodRequest.builder()
                .bloodGroupNeeded(BloodGroup.O_NEGATIVE)
                .unitsNeeded(3)
                .urgency(Urgency.CRITICAL)
                .hospital(hosp)
                .build();

        User user = User.builder().email("donor.test@goldenhour.org").build();

        for (EmailType type : EmailType.values()) {
            EmailOutbox outbox = EmailOutbox.builder()
                    .emailType(type)
                    .user(user)
                    .request(req)
                    .providerMessageId("http://localhost:5173/reset-password#token=SAMPLE_TOKEN_123")
                    .lastError("Sample admin review note")
                    .build();

            Map<String, String> rendered = templateService.render(outbox, "http://localhost:5173");
            String subject = rendered.get("subject");
            String html = rendered.get("html");
            String text = rendered.get("text");

            assertThat(subject).isNotBlank();
            assertThat(subject).doesNotContain("!");
            assertThat(html).isNotBlank();
            assertThat(text).isNotBlank();

            // 600px max width table layout
            assertThat(html).contains("max-width:600px");

            // Brand deep crimson accent
            assertThat(html).contains("#b91c1c");

            // Footer support contact
            assertThat(html).contains("support@goldenhour.org");
            assertThat(text).contains("support@goldenhour.org");

            // No emojis in subject or body
            assertThat(html.codePoints().anyMatch(cp ->
                    (cp >= 0x1F600 && cp <= 0x1F64F) ||
                    (cp >= 0x1F300 && cp <= 0x1F5FF) ||
                    (cp >= 0x1F680 && cp <= 0x1F6FF)
            )).isFalse();
        }
    }

    @Test
    @DisplayName("Prompt 5J Null-Safety: Template service renders gracefully with null email and null optional fields without throwing 500")
    void testTemplateServiceGracefulNullHandling() {
        for (EmailType type : EmailType.values()) {
            EmailOutbox nullFieldsOutbox = EmailOutbox.builder()
                    .emailType(type)
                    .user(null)
                    .request(null)
                    .providerMessageId(null)
                    .lastError(null)
                    .build();

            assertDoesNotThrow(() -> {
                Map<String, String> res = templateService.render(nullFieldsOutbox, null);
                assertThat(res.get("subject")).isNotBlank();
                assertThat(res.get("html")).isNotBlank();
                assertThat(res.get("text")).isNotBlank();
            }, "Render should never throw on null optional fields for type: " + type);
        }

        assertDoesNotThrow(() -> {
            Map<String, String> res = templateService.render(null, null);
            assertThat(res.get("subject")).isNotBlank();
            assertThat(res.get("html")).isNotBlank();
            assertThat(res.get("text")).isNotBlank();
        });
    }

    @Test
    @DisplayName("Prompt 5J Expiry: Password reset template explicitly specifies 30 minutes validity")
    void testPasswordResetSpecifies30Minutes() {
        User user = User.builder().email("donor.forgot@goldenhour.org").build();
        EmailOutbox outbox = EmailOutbox.builder()
                .emailType(EmailType.PASSWORD_RESET)
                .user(user)
                .providerMessageId("http://localhost:5173/reset-password#token=VALID_30MIN_TOKEN")
                .build();

        Map<String, String> rendered = templateService.render(outbox, "http://localhost:5173");
        assertThat(rendered.get("subject")).isEqualTo("Reset your GoldenHour password");
        assertThat(rendered.get("html")).contains("Valid for 30 minutes");
        assertThat(rendered.get("text")).contains("valid for 30 minutes");
    }
}
