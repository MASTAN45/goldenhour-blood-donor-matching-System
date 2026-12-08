package com.lifelink.chat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.service.AiUsageService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;

import java.util.*;

/**
 * Gemini API client via Cloud Run proxy.
 * Extracts usage metadata and enforces daily quota.
 */
@Component
@ConditionalOnProperty(name = "chat.gemini.proxy.enabled", havingValue = "true")
public class GeminiProxyClient {
    private static final Logger log = LoggerFactory.getLogger(GeminiProxyClient.class);

    @Value("${chat.gemini.proxy.url:}")
    private String proxyUrl;

    @Value("${chat.gemini.proxy.token:}")
    private String proxyToken;

    @Value("${chat.gemini.model:gemini-3.5-flash-lite}")
    private String model;

    @Value("${chat.gemini.startup-check:false}")
    private boolean startupCheckEnabled;

    @Autowired
    private AiUsageService aiUsageService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private RestClient restClient;
    private volatile boolean reachable = false;
    private volatile String lastError = "";

    @PostConstruct
    public void init() {
        String cleanProxyUrl = proxyUrl != null ? proxyUrl.trim() : "";
        String cleanToken = proxyToken != null ? proxyToken.trim() : "";
        String cleanModel = model != null ? model.trim() : "";

        List<String> missing = new ArrayList<>();
        if (cleanProxyUrl.isBlank()) missing.add("GEMINI_PROXY_URL");
        if (cleanToken.isBlank()) missing.add("GEMINI_PROXY_TOKEN");
        if (cleanModel.isBlank()) missing.add("GEMINI_MODEL");

        if (!missing.isEmpty()) {
            log.info("Jaanu AI (proxy): OFF (missing: {})", String.join(", ", missing));
            return;
        }

        log.info("Jaanu AI (proxy): ON (model {}, proxy {})", cleanModel, maskUrl(cleanProxyUrl));

        proxyUrl = cleanProxyUrl.replaceAll("/+$", "");
        proxyToken = cleanToken;
        model = cleanModel;

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(10000);
        requestFactory.setReadTimeout(30000);

        restClient = RestClient.builder()
            .baseUrl(proxyUrl + "/v1beta/models/" + model + ":")
            .requestFactory(requestFactory)
            .defaultHeader("Authorization", "Bearer " + proxyToken)
            .defaultHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
            .build();

        if (startupCheckEnabled) {
            performStartupCheck();
        }
    }

    private String maskUrl(String url) {
        if (url == null || url.length() < 20) return "***";
        return url.substring(0, Math.min(30, url.length())) + "***";
    }

    private void performStartupCheck() {
        try {
            Map<String, Object> checkPayload = Map.of(
                "contents", List.of(Map.of(
                    "role", "user",
                    "parts", List.of(Map.of("text", "Reply with OK"))
                )),
                "generationConfig", Map.of("maxOutputTokens", 10, "temperature", 0)
            );
            String checkBody = objectMapper.writeValueAsString(checkPayload);
            var response = restClient.post()
                .uri("generateContent")
                .body(checkBody)
                .retrieve()
                .toEntity(String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                reachable = true;
                lastError = "";
                log.info("Gemini proxy reachable (model {})", model);
            } else {
                lastError = "HTTP " + response.getStatusCode().value();
                log.warn("Gemini proxy startup check failed: {}", lastError);
            }
        } catch (HttpStatusCodeException ex) {
            int status = ex.getStatusCode().value();
            lastError = status == 429 ? "Quota exhausted" : "HTTP " + status;
            if (status == 429) {
                reachable = true; // Proxy is reachable, just rate-limited
            }
            log.warn("Gemini proxy startup check failed: {}", lastError);
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            lastError = msg.length() > 100 ? msg.substring(0, 100) : msg;
            log.warn("Gemini proxy startup check failed: {}", lastError);
        }
    }

    public boolean isEnabled() {
        return restClient != null;
    }

    public boolean isReachable() {
        return reachable;
    }

    public String getModel() {
        return model;
    }

    public String getLastError() {
        return lastError;
    }

    /**
     * Ask Gemini via proxy. Extracts and records actual token usage.
     * Enforces daily quota before making request.
     * Returns null on any error (caller falls back to FAQ).
     */
    public String ask(String systemPrompt, String userQuestion) {
        if (!isEnabled() || userQuestion == null || userQuestion.isBlank()) {
            return null;
        }

        // Check if AI is available (quota not exhausted, not manually disabled)
        if (!aiUsageService.isAiAvailable()) {
            log.debug("AI unavailable (quota exhausted or manually disabled)");
            return null;
        }

        // Reserve tokens (estimate: ~300 tokens for typical chatbot request)
        String requestId = aiUsageService.reserveTokens(300);
        if (requestId == null) {
            log.debug("AI daily quota exhausted, using FAQ fallback");
            return null;
        }

        long startTime = System.currentTimeMillis();

        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("contents", List.of(Map.of(
                "role", "user",
                "parts", List.of(Map.of("text", userQuestion))
            )));
            payload.put("systemInstruction", Map.of(
                "parts", List.of(Map.of("text", systemPrompt))
            ));
            payload.put("generationConfig", Map.of(
                "maxOutputTokens", 200,
                "temperature", 0.3
            ));

            String body = objectMapper.writeValueAsString(payload);
            String respBody = restClient.post()
                .uri("generateContent")
                .body(body)
                .retrieve()
                .body(String.class);

            long duration = System.currentTimeMillis() - startTime;

            if (respBody == null || respBody.isBlank()) {
                aiUsageService.recordUsage(requestId, model, null, null, null,
                    "FAILED", "EMPTY_RESPONSE", 200, duration);
                return null;
            }

            JsonNode root = objectMapper.readTree(respBody);

            // Extract answer
            JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
            String answer = null;
            if (!textNode.isMissingNode() && !textNode.isNull()) {
                answer = textNode.asText("").trim();
            }

            // Extract usage metadata
            JsonNode usageNode = root.path("usageMetadata");
            Long inputTokens = usageNode.has("promptTokenCount") ? usageNode.get("promptTokenCount").asLong() : null;
            Long outputTokens = usageNode.has("candidatesTokenCount") ? usageNode.get("candidatesTokenCount").asLong() : null;
            Long totalTokens = usageNode.has("totalTokenCount") ? usageNode.get("totalTokenCount").asLong() : null;

            // Record actual usage
            if (answer != null && !answer.isBlank()) {
                aiUsageService.recordUsage(requestId, model, inputTokens, outputTokens, totalTokens,
                    "SUCCESS", null, 200, duration);
                lastError = "";
                reachable = true;
                return answer;
            } else {
                aiUsageService.recordUsage(requestId, model, inputTokens, outputTokens, totalTokens,
                    "FAILED", "NO_TEXT_IN_RESPONSE", 200, duration);
                return null;
            }

        } catch (HttpStatusCodeException ex) {
            long duration = System.currentTimeMillis() - startTime;
            int status = ex.getStatusCode().value();
            String errorCategory = categorizeError(status);
            lastError = errorCategory;

            aiUsageService.recordUsage(requestId, model, null, null, null,
                status == 429 ? "RATE_LIMITED" : "FAILED", errorCategory, status, duration);

            log.warn("Gemini proxy call failed: {} (HTTP {})", errorCategory, status);
            return null;

        } catch (Exception e) {
            long duration = System.currentTimeMillis() - startTime;
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            lastError = msg.length() > 100 ? msg.substring(0, 100) : msg;

            aiUsageService.recordUsage(requestId, model, null, null, null,
                "FAILED", "EXCEPTION_" + e.getClass().getSimpleName(), null, duration);

            log.warn("Gemini proxy call failed: {}", lastError);
            return null;
        }
    }

    private String categorizeError(int httpStatus) {
        return switch (httpStatus) {
            case 400 -> "BAD_REQUEST";
            case 401 -> "UNAUTHORIZED";
            case 403 -> "FORBIDDEN";
            case 404 -> "NOT_FOUND";
            case 429 -> "RATE_LIMITED";
            case 500 -> "UPSTREAM_ERROR";
            case 502 -> "BAD_GATEWAY";
            case 503 -> "SERVICE_UNAVAILABLE";
            case 504 -> "GATEWAY_TIMEOUT";
            default -> "HTTP_" + httpStatus;
        };
    }
}
