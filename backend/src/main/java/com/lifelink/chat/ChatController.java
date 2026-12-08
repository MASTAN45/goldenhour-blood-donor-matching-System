package com.lifelink.chat;

import com.lifelink.chat.ChatDtos.*;
import com.lifelink.service.AiUsageService;
import com.lifelink.entity.User;
import com.lifelink.repository.UserRepository;
import com.lifelink.security.AuthUser;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
public class ChatController {

    private static final Logger log = LoggerFactory.getLogger(ChatController.class);

    private final ChatService chatService;
    private final FaqEngine faqEngine;
    private final GeminiClient geminiClient;
    private final AiUsageService aiUsageService;
    private final UserRepository userRepository;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private GeminiProxyClient proxyClient;
    private final ChatUnansweredRepository unansweredRepo;
    private final ChatFeedbackRepository feedbackRepo;

    public ChatController(ChatService chatService, FaqEngine faqEngine,
                          GeminiClient geminiClient,
                          AiUsageService aiUsageService,
                          UserRepository userRepository,
                          ChatUnansweredRepository unansweredRepo,
                          ChatFeedbackRepository feedbackRepo) {
        this.chatService = chatService;
        this.faqEngine = faqEngine;
        this.geminiClient = geminiClient;
        this.aiUsageService = aiUsageService;
        this.userRepository = userRepository;
        this.unansweredRepo = unansweredRepo;
        this.feedbackRepo = feedbackRepo;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void logChatEndpoints() {
        log.info("ChatController (@RequestMapping /api/v1) build={} commit={} endpoints: POST /api/v1/chat, POST /api/v1/chat/feedback, GET /api/v1/faq, GET /api/v1/admin/chat/health, GET /api/v1/admin/chat/stats, GET /api/v1/admin/chat/unanswered, POST /api/v1/admin/chat/unanswered/{{id}}/resolve",
            com.lifelink.config.BuildInfoContributor.BUILD_TIME,
            com.lifelink.config.BuildInfoContributor.GIT_COMMIT);
    }

    @PostMapping("/chat")
    @PreAuthorize("hasAnyRole('DONOR', 'REQUESTER', 'ADMIN')")
    public ResponseEntity<ChatResponse> chat(@Valid @RequestBody ChatRequest request,
                                             @AuthenticationPrincipal AuthUser authUser) {
        User user = userRepository.findById(authUser.id())
            .orElseThrow(() -> new IllegalStateException("User not found"));
        ChatResponse response = chatService.chat(request.message(), user);
        if ("rate_limited".equals(response.source())) {
            return ResponseEntity.status(429).body(response);
        }
        return ResponseEntity.ok(response);
    }

    @PostMapping("/chat/feedback")
    @PreAuthorize("hasAnyRole('DONOR', 'REQUESTER', 'ADMIN')")
    public ResponseEntity<Void> feedback(@Valid @RequestBody FeedbackRequest request,
                                         @AuthenticationPrincipal AuthUser authUser) {
        chatService.saveFeedback(request, authUser.role());
        return ResponseEntity.ok().build();
    }

    @GetMapping("/faq")
    @PreAuthorize("permitAll()")
    public ResponseEntity<List<FaqEntry>> getFaq(@AuthenticationPrincipal AuthUser authUser) {
        String role = authUser != null ? authUser.role() : "DONOR";
        List<FaqEntry> entries = faqEngine.getEntriesForRole(role);
        return ResponseEntity.ok(entries);
    }

    @GetMapping("/admin/chat/health")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> chatHealth(@AuthenticationPrincipal AuthUser authUser) {
        var settings = aiUsageService.getSettings();
        var todayUsage = aiUsageService.getTodayUsage();
        
        Map<String, Object> health = new java.util.HashMap<>();
        health.put("aiEnabled", settings.getAiEnabled());
        health.put("aiManuallyDisabled", settings.getAiManuallyDisabled());
        health.put("faqEnabled", settings.getFaqEnabled());
        health.put("aiAvailable", aiUsageService.isAiAvailable());
        health.put("currentStatus", settings.getCurrentStatus());
        health.put("model", geminiClient.getModel() != null ? geminiClient.getModel() : "");
        health.put("proxyEnabled", proxyClient != null && proxyClient.isEnabled());
        health.put("dailyTokenLimit", settings.getDailyTokenLimit());
        health.put("tokensUsedToday", todayUsage.getTotalTokens());
        health.put("remainingTokens", aiUsageService.getRemainingTokens());
        health.put("usagePercentage", aiUsageService.getUsagePercentage());
        health.put("requestsToday", todayUsage.getTotalRequests());
        health.put("legacyDailyCap", geminiClient.getDailyCap());
        health.put("dailyCap", geminiClient.getDailyCap()); // Backward compatibility
        health.put("legacyCallsToday", geminiClient.getCallsToday());
        health.put("lastError", settings.getLastError() != null ? settings.getLastError() : "");
        
        return ResponseEntity.ok(health);
    }

    @GetMapping("/admin/chat/unanswered")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Page<UnansweredQuestionView>> getUnanswered(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @AuthenticationPrincipal AuthUser authUser) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);
        Page<UnansweredQuestionView> result = unansweredRepo.findByResolvedFalseOrderByCreatedAtDesc(
            PageRequest.of(safePage, safeSize))
            .map(q -> new UnansweredQuestionView(q.getId(), q.getQuestion(), q.getUserRole(), q.isResolved(), q.getCreatedAt()));
        return ResponseEntity.ok(result);
    }

    @PostMapping("/admin/chat/unanswered/{id}/resolve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Void> resolveUnanswered(@PathVariable Long id,
                                                   @AuthenticationPrincipal AuthUser authUser) {
        ChatUnanswered q = unansweredRepo.findById(id)
            .orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(
                org.springframework.http.HttpStatus.NOT_FOUND, "Question not found"));
        q.setResolved(true);
        unansweredRepo.save(q);
        return ResponseEntity.ok().build();
    }

    @GetMapping("/admin/chat/stats")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> chatStats(@AuthenticationPrincipal AuthUser authUser) {
        return ResponseEntity.ok(Map.of(
            "unansweredCount", unansweredRepo.countByResolvedFalse(),
            "helpfulCount", feedbackRepo.countByHelpfulTrue(),
            "notHelpfulCount", feedbackRepo.countByHelpfulFalse()
        ));
    }
}
