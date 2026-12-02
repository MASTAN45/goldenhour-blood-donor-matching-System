package com.lifelink.email;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestTemplate;

import java.util.List;
import java.util.Map;

/**
 * Production email sender using the Brevo (formerly Sendinblue) Transactional Email API v3.
 * Active when email.provider=brevo.
 *
 * Required environment variables (see docs/EMAIL_SETUP.md):
 *   BREVO_API_KEY   - Brevo API key (starts with "xkeysib-")
 *   EMAIL_FROM      - Verified sender email address
 *   EMAIL_FROM_NAME - Sender display name (default: GoldenHour)
 */
@Component
@ConditionalOnProperty(name = "email.provider", havingValue = "brevo")
@Slf4j
public class BrevoEmailSender implements EmailSender {

    private static final String DEFAULT_BREVO_API_URL = "https://api.brevo.com/v3/smtp/email";

    private final RestTemplate restTemplate;

    public BrevoEmailSender() {
        org.springframework.http.client.SimpleClientHttpRequestFactory factory = new org.springframework.http.client.SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(5000);
        factory.setReadTimeout(5000);
        this.restTemplate = new RestTemplate(factory);
    }

    @Value("${email.brevo.api-url:https://api.brevo.com/v3/smtp/email}")
    private String apiUrl;

    @Value("${email.brevo.api-key}")
    private String apiKey;

    @Value("${email.from.email}")
    private String fromEmail;

    @Value("${email.from.name:GoldenHour}")
    private String fromName;

    @Override
    public String send(String to, String subject, String htmlBody) throws EmailSendException {
        if (apiKey == null || apiKey.isBlank()) {
            throw new EmailSendException("BREVO_API_KEY is not set — cannot send email");
        }

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("api-key", apiKey);

        Map<String, Object> body = Map.of(
            "sender", Map.of("email", fromEmail, "name", fromName),
            "to", List.of(Map.of("email", to)),
            "subject", subject,
            "htmlContent", htmlBody
        );

        HttpEntity<Map<String, Object>> entity = new HttpEntity<>(body, headers);

        try {
            String targetUrl = apiUrl != null && !apiUrl.isBlank() ? apiUrl : DEFAULT_BREVO_API_URL;
            @SuppressWarnings("unchecked")
            Map<String, Object> response = restTemplate.postForObject(targetUrl, entity, Map.class);
            String messageId = response != null && response.containsKey("messageId")
                ? String.valueOf(response.get("messageId")) : null;
            log.info("[BREVO] Sent to={} subject={} messageId={}", to, subject, messageId);
            return messageId;
        } catch (HttpClientErrorException | HttpServerErrorException ex) {
            log.warn("[BREVO] HTTP {} sending to={}: {}", ex.getStatusCode(), to, ex.getResponseBodyAsString());
            throw new EmailSendException("Brevo HTTP " + ex.getStatusCode() + ": " + ex.getResponseBodyAsString(), ex);
        } catch (Exception ex) {
            log.warn("[BREVO] Failed to send to={}: {}", to, ex.getMessage());
            throw new EmailSendException("Brevo send failed: " + ex.getMessage(), ex);
        }
    }

    @Override
    public String providerName() {
        return "brevo";
    }
}
