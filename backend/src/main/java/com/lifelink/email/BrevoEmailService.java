package com.lifelink.email;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@ConditionalOnProperty(name = "email.provider", havingValue = "brevo")
@Slf4j
public class BrevoEmailService implements EmailService {
    
    private static final String BREVO_API_URL = "https://api.brevo.com/v3/smtp/email";
    private static final Set<String> NON_DELIVERABLE_DOMAINS = Set.of(
        "test", "example.com", "example.org", "localhost", "lifelink.test"
    );
    
    private final HttpClient httpClient;
    private final ObjectMapper objectMapper;
    private final String apiKey;
    private final String fromEmail;
    private final String fromName;
    
    public BrevoEmailService(
            @Value("${email.brevo.api-key}") String apiKey,
            @Value("${email.from.email}") String fromEmail,
            @Value("${email.from.name}") String fromName,
            ObjectMapper objectMapper) {
        this.apiKey = apiKey;
        this.fromEmail = fromEmail;
        this.fromName = fromName;
        this.objectMapper = objectMapper;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }
    
    @Override
    public String sendEmail(
            String to,
            String subject,
            String htmlContent,
            String textContent,
            Map<String, String> headers,
            String[] tags) throws EmailSendException {
        
        if (!isDeliverableAddress(to)) {
            log.debug("Skipping non-deliverable address: {}", maskEmail(to));
            return null;
        }
        
        try {
            var payload = Map.of(
                "sender", Map.of("email", fromEmail, "name", fromName),
                "to", List.of(Map.of("email", to)),
                "subject", subject,
                "htmlContent", htmlContent,
                "textContent", textContent,
                "headers", headers != null ? headers : Map.of(),
                "tags", tags != null ? List.of(tags) : List.of()
            );
            
            String jsonPayload = objectMapper.writeValueAsString(payload);
            
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create(BREVO_API_URL))
                    .timeout(Duration.ofSeconds(5))
                    .header("api-key", apiKey)
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(jsonPayload))
                    .build();
            
            HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString());
            
            if (response.statusCode() >= 200 && response.statusCode() < 300) {
                @SuppressWarnings("unchecked")
                Map<String, Object> responseBody = objectMapper.readValue(response.body(), Map.class);
                String messageId = (String) responseBody.get("messageId");
                log.info("Email sent successfully to {} via Brevo, messageId: {}", maskEmail(to), messageId);
                return messageId;
            } else {
                String errorMsg = String.format("Brevo API error: %d - %s", response.statusCode(), response.body());
                log.error("Failed to send email to {}: {}", maskEmail(to), errorMsg);
                throw new EmailSendException(errorMsg);
            }
            
        } catch (EmailSendException e) {
            throw e;
        } catch (Exception e) {
            log.error("Exception sending email to {}: {}", maskEmail(to), e.getMessage());
            throw new EmailSendException("Failed to send email", e);
        }
    }
    
    @Override
    public boolean isDeliverableAddress(String email) {
        if (email == null || !email.contains("@")) {
            return false;
        }
        String domain = email.substring(email.indexOf("@") + 1).toLowerCase();
        return !NON_DELIVERABLE_DOMAINS.contains(domain);
    }
    
    private String maskEmail(String email) {
        if (email == null || !email.contains("@")) {
            return "***";
        }
        String[] parts = email.split("@");
        if (parts[0].length() <= 2) {
            return "***@" + parts[1];
        }
        return parts[0].charAt(0) + "***@" + parts[1];
    }
}
