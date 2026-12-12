package com.lifelink.chat;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import com.lifelink.service.AiUsageService;
import org.springframework.beans.factory.annotation.Autowired;

@Component
public class GeminiClient {
    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    @Value("${chat.gemini.api-key:}")
    private String apiKey;

    @Value("${chat.gemini.model:}")
    private String model;

    @Value("${chat.gemini.daily-cap:900}")
    private int dailyCap;

    @Value("${chat.gemini.startup-check:true}")
    private boolean startupCheckEnabled;

    @Value("${chat.gemini.base-url:https://generativelanguage.googleapis.com/v1beta/models}")
    private String baseUrl;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final AtomicInteger dailyCount = new AtomicInteger(0);
    private volatile LocalDate countDate = LocalDate.now();
    private volatile boolean reachable = false;
    private volatile String lastError = "";

    private RestClient restClient;
    private RestClient startupCheckClient;
    
    @Autowired(required = false)
    private AiUsageService aiUsageService;

    @PostConstruct
    public void init() {
        String cleanKey = apiKey != null ? apiKey.trim() : "";
        String cleanModel = model != null ? model.trim() : "";
        apiKey = cleanKey;
        model = cleanModel;

        List<String> missing = new ArrayList<>();
        if (cleanKey.isBlank()) missing.add("GEMINI_API_KEY");
        if (cleanModel.isBlank()) missing.add("GEMINI_MODEL");

        if (!missing.isEmpty()) {
            log.info("Jaanu AI fallback: OFF (missing: {})", String.join(", ", missing));
            return;
        }

        log.info("Jaanu AI fallback: ON (model {})", cleanModel);

        String targetBaseUrl = (baseUrl != null ? baseUrl.trim() : "https://generativelanguage.googleapis.com/v1beta/models")
            .replaceAll("/+$", "");

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(5000);
        requestFactory.setReadTimeout(15000);

        restClient = RestClient.builder()
            .baseUrl(targetBaseUrl + "/" + cleanModel + ":")
            .requestFactory(requestFactory)
            .defaultHeader("x-goog-api-key", cleanKey)
            .defaultHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
            .build();

        SimpleClientHttpRequestFactory checkFactory = new SimpleClientHttpRequestFactory();
        checkFactory.setConnectTimeout(5000);
        checkFactory.setReadTimeout(5000);

        startupCheckClient = RestClient.builder()
            .baseUrl(targetBaseUrl + "/" + cleanModel + ":")
            .requestFactory(checkFactory)
            .defaultHeader("x-goog-api-key", cleanKey)
            .defaultHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
            .build();

        if (!startupCheckEnabled) {
            return;
        }

        performStartupSelfCheck();
    }

    private void performStartupSelfCheck() {
        try {
            Map<String, Object> checkPayload = Map.of(
                "contents", List.of(Map.of(
                    "role", "user",
                    "parts", List.of(Map.of("text", "Reply with OK"))
                )),
                "generationConfig", Map.of("maxOutputTokens", 10, "temperature", 0)
            );
            String checkBody = objectMapper.writeValueAsString(checkPayload);
            var response = startupCheckClient.post()
                .uri("generateContent")
                .body(checkBody)
                .retrieve()
                .toEntity(String.class);

            if (response.getStatusCode().is2xxSuccessful()) {
                reachable = true;
                lastError = "";
                log.info("Gemini reachable (model {})", model);
            } else {
                lastError = "HTTP " + response.getStatusCode().value();
                log.warn("Gemini startup check failed: {}", lastError);
            }
        } catch (HttpStatusCodeException ex) {
            int status = ex.getStatusCode().value();
            if (status == 404) {
                lastError = "Model name not found: check GEMINI_MODEL";
            } else if (status == 401 || status == 403) {
                lastError = "Invalid API key or permission denied";
            } else if (status == 429) {
                lastError = "Quota exhausted";
                reachable = true;
            } else {
                lastError = "HTTP " + status;
            }
            String responseBody = ex.getResponseBodyAsString();
            if (responseBody != null && !responseBody.isEmpty()) {
                log.warn("Gemini HTTP {} response: {}", status, responseBody);
            }
            log.warn("Gemini startup check failed: {}", lastError);
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            if (msg.contains("404")) {
                lastError = "Model name not found: check GEMINI_MODEL";
            } else if (msg.contains("401") || msg.contains("403")) {
                lastError = "Invalid API key or permission denied";
            } else if (msg.contains("429")) {
                lastError = "Quota exhausted";
                reachable = true;
            } else {
                lastError = msg.length() > 100 ? msg.substring(0, 100) : msg;
            }
            log.warn("Gemini startup check failed: {}", lastError);
        }
    }

    public boolean isEnabled() {
        return restClient != null;
    }

    public boolean isReachable() { return reachable; }
    public String getModel() { return model; }
    public int getCallsToday() { return dailyCount.get(); }
    public int getDailyCap() { return dailyCap; }
    public String getLastError() { return lastError; }

    /**
     * Ask Gemini. Only the question text is sent â€” never names, phones, emails, locations or profile data.
     * Returns null on any error (caller falls back silently).
     */
    public String ask(String systemPrompt, String userQuestion) {
        if (!isEnabled() || userQuestion == null || userQuestion.isBlank()) return null;

        // Check if AI is available (admin disable or quota exhausted)
        if (aiUsageService != null && !aiUsageService.isAiAvailable()) {
            log.debug("AI unavailable (admin disabled or quota exhausted)");
            return null;
        }

        LocalDate today = LocalDate.now();
        if (!today.equals(countDate)) {
            countDate = today;
            dailyCount.set(0);
        }
        if (dailyCount.incrementAndGet() > dailyCap) {
            log.debug("Gemini daily cap reached ({}/{})", dailyCount.get(), dailyCap);
            return null;
        }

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

            if (respBody == null || respBody.isBlank()) return null;

            JsonNode root = objectMapper.readTree(respBody);
            JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
            if (textNode.isMissingNode() || textNode.isNull()) return null;

            String answer = textNode.asText("").trim();
            if (answer.isBlank()) return null;

            lastError = "";
            reachable = true;
            return answer;
        } catch (HttpStatusCodeException ex) {
            int status = ex.getStatusCode().value();
            lastError = status == 429 ? "Quota exhausted" : "HTTP " + status;
            log.warn("Gemini call failed: {}", lastError);
            return null;
        } catch (Exception e) {
            String msg = e.getMessage() != null ? e.getMessage() : e.getClass().getSimpleName();
            lastError = msg.length() > 100 ? msg.substring(0, 100) : msg;
            log.warn("Gemini call failed: {}", lastError);
            return null;
        }
    }
}
