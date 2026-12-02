package com.lifelink.controller;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.lifelink.config.BuildInfoContributor;
import com.lifelink.dto.AdminDtos.PasswordResetAuditView;
import com.lifelink.email.EmailOutboxProcessor;
import com.lifelink.email.EmailSender;
import com.lifelink.entity.EmailOutbox;
import com.lifelink.entity.EmailStatus;
import com.lifelink.entity.EmailType;
import com.lifelink.entity.PasswordResetAudit;
import com.lifelink.entity.User;
import com.lifelink.repository.EmailOutboxRepository;
import com.lifelink.repository.PasswordResetAuditRepository;
import com.lifelink.security.AuthUser;
import com.lifelink.service.EmailTemplateService;
import com.lifelink.util.EmailDomainUtils;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Admin email management endpoints.
 * GET  /admin/email/health        — engine status, worker health, build metadata
 * GET  /admin/email/outbox        — full outbox log with filtering & status counts
 * POST /admin/email/test          — send a real transactional test email with strict validation
 * POST /admin/email/{id}/retry    — retry a FAILED outbox record
 * GET  /admin/email/preview/{type} — rendered HTML preview with sample data
 * GET  /admin/email/password-reset-audits — audit trail of password reset attempts
 */
@RestController
@RequestMapping("/api/v1/admin/email")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@Slf4j
public class AdminEmailController {

    private final EmailOutboxRepository outbox;
    private final EmailSender sender;
    private final EmailOutboxProcessor outboxProcessor;
    private final com.lifelink.service.EmailSenderService emailSenderService;
    private final EmailTemplateService templateService;
    private final PasswordResetAuditRepository auditRepo;

    @Value("${email.provider:log}")
    private String emailProvider;

    @Value("${test.email.to:${TEST_EMAIL_TO:}}")
    private String testEmailTo;

    @Value("${email.daily-budget:250}")
    private int dailyBudget;

    @Value("${app.base-url:http://localhost:5173}")
    private String appBaseUrl;

    // ─── DTOs ────────────────────────────────────────────────────────────────

    public record TestEmailRequest(
            @NotBlank(message = "Enter a real recipient address")
            @Email(message = "Enter a valid email address")
            @JsonAlias({"recipient", "email", "toEmail"})
            String to
    ) {}

    public record OutboxRow(
            Long id,
            String emailType,
            String recipientEmail,
            String status,
            int attempts,
            String lastError,
            String providerMessageId,
            LocalDateTime createdAt,
            LocalDateTime sentAt
    ) {}

    public record OutboxSummary(
            String provider,
            boolean liveMode,
            long todayUsed,
            int dailyBudget,
            long pending,
            long sent,
            long failed,
            long skipped,
            long loggedOnly,
            long delivered,
            List<FailureRow> recentFailures,
            List<String> missingVariables,
            List<OutboxRow> rows) {
    }

    public record FailureRow(
            Long id,
            String emailType,
            String recipientEmail,
            int attempts,
            String lastError,
            LocalDateTime createdAt) {
    }

    public record RetryResult(Long id, String status) {
    }

    // ─── Endpoints ───────────────────────────────────────────────────────────

    @GetMapping("/health")
    public Map<String, Object> health() {
        LocalDateTime lastRun = outboxProcessor.getLastRunTime();
        long pending = outbox.countByStatus(EmailStatus.PENDING);
        long loggedOnly = outbox.countByStatus(EmailStatus.LOGGED_ONLY);
        LocalDateTime dayAgo = LocalDateTime.now().minusHours(24);
        long failed24h = outbox.countFailedSince(dayAgo);
        boolean stale = outboxProcessor.hasStalePendingEmails();
        boolean hasTemplateFailure = outbox.findAll().stream()
                .anyMatch(r -> r.getLastError() != null && r.getLastError().contains("TEMPLATE_BUILD_ERROR"));

        Map<String, Object> map = new LinkedHashMap<>();
        map.put("provider", sender.providerName());
        map.put("liveMode", "brevo".equalsIgnoreCase(sender.providerName()));
        map.put("workerLastRunTime", lastRun != null ? lastRun.toString() : "never");
        map.put("pendingCount", pending);
        map.put("loggedOnlyCount", loggedOnly);
        map.put("hasLoggedOnly", loggedOnly > 0);
        map.put("failed24h", failed24h);
        map.put("stalePending", stale);
        map.put("hasTemplateBuildFailure", hasTemplateFailure);
        map.put("buildTime", BuildInfoContributor.BUILD_TIME);
        map.put("gitCommit", BuildInfoContributor.GIT_COMMIT);
        return map;
    }

    @GetMapping("/budget")
    public Map<String, Object> budget() {
        return emailSenderService.getBudgetStatus();
    }

    @GetMapping("/outbox")
    public OutboxSummary outbox(
            @AuthenticationPrincipal AuthUser user,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String type,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "100") int size) {

        log.info("[AUDIT] Admin {} viewed email outbox (status={}, type={}, search={})",
                user.id(), status, type, search);

        LocalDateTime startOfDay = LocalDateTime.now(ZoneId.of("Asia/Kolkata"))
                .withHour(0).withMinute(0).withSecond(0).withNano(0);

        long todayUsed = outbox.countSentEmailsSince(startOfDay);
        List<EmailOutbox> allRows = outbox.findAll();

        long pending    = allRows.stream().filter(r -> r.getStatus() == EmailStatus.PENDING).count();
        long sent       = allRows.stream().filter(r -> r.getStatus() == EmailStatus.SENT).count();
        long delivered  = allRows.stream().filter(r -> r.getStatus() == EmailStatus.DELIVERED).count();
        long failed     = allRows.stream().filter(r -> r.getStatus() == EmailStatus.FAILED).count();
        long skipped    = allRows.stream().filter(r -> r.getStatus() == EmailStatus.SKIPPED).count();
        long loggedOnly = allRows.stream().filter(r -> r.getStatus() == EmailStatus.LOGGED_ONLY).count();

        // Recent failures (for backward-compatibility with earlier components)
        List<FailureRow> failures = allRows.stream()
                .filter(r -> r.getStatus() == EmailStatus.FAILED && r.getLastError() != null)
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .limit(50)
                .map(r -> new FailureRow(
                        r.getId(),
                        r.getEmailType().name(),
                        r.getUser() != null ? maskEmail(r.getUser().getEmail()) : "unknown",
                        r.getAttempts(),
                        r.getLastError(),
                        r.getCreatedAt()))
                .toList();

        // Filtered outbox rows for table view
        String statusFilter = status != null && !status.equalsIgnoreCase("ALL") ? status.toUpperCase() : null;
        String typeFilter = type != null && !type.equalsIgnoreCase("ALL") ? type.toUpperCase() : null;
        String searchFilter = search != null ? search.trim().toLowerCase() : null;

        List<OutboxRow> filteredRows = allRows.stream()
                .sorted((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()))
                .filter(r -> statusFilter == null || r.getStatus().name().equalsIgnoreCase(statusFilter))
                .filter(r -> typeFilter == null || r.getEmailType().name().equalsIgnoreCase(typeFilter))
                .filter(r -> {
                    if (searchFilter == null || searchFilter.isEmpty()) return true;
                    String email = r.getUser() != null && r.getUser().getEmail() != null ? r.getUser().getEmail().toLowerCase() : "";
                    String err = r.getLastError() != null ? r.getLastError().toLowerCase() : "";
                    String msgId = r.getProviderMessageId() != null ? r.getProviderMessageId().toLowerCase() : "";
                    return email.contains(searchFilter) || err.contains(searchFilter) || msgId.contains(searchFilter);
                })
                .skip((long) page * size)
                .limit(size)
                .map(r -> new OutboxRow(
                        r.getId(),
                        r.getEmailType().name(),
                        r.getUser() != null ? r.getUser().getEmail() : "unknown",
                        r.getStatus().name(),
                        r.getAttempts(),
                        r.getLastError(),
                        r.getProviderMessageId(),
                        r.getCreatedAt(),
                        r.getSentAt()))
                .toList();

        return new OutboxSummary(
                emailProvider,
                "brevo".equalsIgnoreCase(emailProvider),
                todayUsed,
                dailyBudget,
                pending, sent, failed, skipped, loggedOnly, delivered,
                failures,
                emailSenderService.getMissingVariables(),
                filteredRows);
    }

    @PostMapping("/{id}/retry")
    public RetryResult retry(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        log.info("[AUDIT] Admin {} retrying email outbox id={}", user.id(), id);

        EmailOutbox row = outbox.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Email outbox row not found"));

        if (row.getStatus() != EmailStatus.FAILED && row.getStatus() != EmailStatus.PENDING
                && row.getStatus() != EmailStatus.LOGGED_ONLY && row.getStatus() != EmailStatus.SKIPPED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Can only retry FAILED, LOGGED_ONLY, SKIPPED or PENDING rows, current status: " + row.getStatus());
        }

        row.setStatus(EmailStatus.PENDING);
        row.setAttempts(0);
        row.setLastError(null);
        row.setNextAttemptAt(null);
        outbox.save(row);

        return new RetryResult(id, "PENDING");
    }

    @PostMapping("/{id}/requeue")
    public RetryResult requeue(@AuthenticationPrincipal AuthUser user, @PathVariable Long id) {
        return retry(user, id);
    }

    @PostMapping("/test")
    public Map<String, String> test(@AuthenticationPrincipal AuthUser user,
                                    @Valid @RequestBody(required = false) TestEmailRequest body) {
        log.info("[AUDIT] Admin {} requested test email send", user.id());

        // Resolve target email: 1) typed address in body, 2) TEST_EMAIL_TO env/property. ZERO fallback to caller email.
        String target = null;
        if (body != null && body.to() != null && !body.to().trim().isBlank()) {
            target = body.to().trim();
        } else if (testEmailTo != null && !testEmailTo.trim().isBlank()) {
            target = testEmailTo.trim();
        }

        if (target == null || target.isBlank()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a real recipient address");
        }

        // Refuse reserved test domains (.test, .example, .invalid, .localhost)
        if (EmailDomainUtils.isTestDomain(target)) {
            log.warn("[AUDIT] Admin {} test email refused: recipient {} is a reserved test domain", user.id(), target);
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Reserved test domain (.test, .example, .invalid, .localhost) is not permitted. Please enter a real recipient address.");
        }

        String testSubject = "GoldenHour email test — " + sender.providerName();
        String testBody = """
                <html><body style="font-family:sans-serif;padding:20px;">
                <h2>GoldenHour Email Test</h2>
                <p>This is a test email sent from the admin console.</p>
                <p>Provider: <strong>%s</strong></p>
                <p>Recipient: <strong>%s</strong></p>
                <p>Time: %s</p>
                <p>If you received this, the email delivery pipeline is functioning correctly.</p>
                </body></html>
                """.formatted(
                HtmlUtils.htmlEscape(sender.providerName()),
                HtmlUtils.htmlEscape(target),
                LocalDateTime.now(ZoneId.of("Asia/Kolkata")));

        try {
            String messageId = sender.send(target, testSubject, testBody);
            log.info("[AUDIT] Admin {} test email sent to {}, messageId={}", user.id(), target, messageId);
            return Map.of(
                    "status", "SENT",
                    "provider", sender.providerName(),
                    "recipient", maskEmail(target),
                    "messageId", messageId != null ? messageId : ""
            );
        } catch (Exception e) {
            log.warn("[AUDIT] Admin {} test email failed to {}: {}", user.id(), target, e.getMessage());
            return Map.of(
                    "status", "FAILED",
                    "provider", sender.providerName(),
                    "error", e.getMessage() != null ? e.getMessage() : "Send failure",
                    "recipient", maskEmail(target)
            );
        }
    }

    @GetMapping("/password-reset-audits")
    public List<PasswordResetAuditView> getPasswordResetAudits() {
        return auditRepo.findTop50ByOrderByCreatedAtDesc().stream()
                .map(a -> new PasswordResetAuditView(
                        a.getId(), a.getEmail(), a.getIpAddress(),
                        a.getReasonCode(), a.getDetails(), a.getCreatedAt()))
                .toList();
    }

    @GetMapping("/preview/{type}")
    public Map<String, String> preview(@PathVariable String type) {
        EmailType emailType;
        try {
            emailType = EmailType.valueOf(type.toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Unknown email type: " + type + ". Valid types: " +
                    List.of(EmailType.values()).stream().map(Enum::name).toList());
        }

        EmailOutbox sample = EmailOutbox.builder()
                .emailType(emailType)
                .user(User.builder().email("donor.preview@goldenhour.org").build())
                .providerMessageId(appBaseUrl + "/reset-password#token=SAMPLE_TOKEN_PREVIEW")
                .lastError("Documentation incomplete during verification review")
                .build();
        Map<String, String> rendered = templateService.render(sample, appBaseUrl);
        String subject = rendered.getOrDefault("subject", "GoldenHour Notification");
        String html = rendered.getOrDefault("html", "<p>Sample email</p>");
        String text = rendered.getOrDefault("text", "Sample email text");

        return Map.of("type", emailType.name(), "subject", subject, "html", html, "text", text);
    }

    // ─── Helpers ─────────────────────────────────────────────────────────────

    /** Mask recipient for display: shaikmastanvali2308@gmail.com -> s***@gmail.com */
    public static String maskEmail(String email) {
        if (email == null || !email.contains("@")) return "***";
        String[] parts = email.split("@", 2);
        String local = parts[0];
        String masked = local.length() > 2
                ? local.charAt(0) + "***"
                : local.charAt(0) + "*";
        return masked + "@" + parts[1];
    }
}
