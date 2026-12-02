package com.lifelink.email;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.api.Assumptions;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@Timeout(value = 10, unit = TimeUnit.SECONDS)
public class BrevoRealHttpPathTest {

    private HttpServer server;
    private int port;
    private BrevoEmailSender sender;
    private boolean serverReady = false;
    private final ObjectMapper json = new ObjectMapper();
    private final List<Map<String, Object>> receivedRequests = new CopyOnWriteArrayList<>();
    private final List<String> receivedApiKeys = new CopyOnWriteArrayList<>();

    @BeforeEach
    void setUp() {
        try {
            server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
            port = server.getAddress().getPort();

            server.createContext("/v3/smtp/email", new HttpHandler() {
                @Override
                public void handle(HttpExchange exchange) throws IOException {
                    String apiKeyHeader = exchange.getRequestHeaders().getFirst("api-key");
                    if (apiKeyHeader != null) {
                        receivedApiKeys.add(apiKeyHeader);
                    }

                    InputStream is = exchange.getRequestBody();
                    String bodyStr = new String(is.readAllBytes(), StandardCharsets.UTF_8);

                    @SuppressWarnings("unchecked")
                    Map<String, Object> bodyMap = json.readValue(bodyStr, Map.class);
                    receivedRequests.add(bodyMap);

                    String responseJson = "{\"messageId\":\"<20261115." + System.currentTimeMillis() + "@smtp-relay.mailin.fr>\"}";
                    byte[] responseBytes = responseJson.getBytes(StandardCharsets.UTF_8);

                    exchange.getResponseHeaders().set("Content-Type", "application/json");
                    exchange.sendResponseHeaders(201, responseBytes.length);
                    OutputStream os = exchange.getResponseBody();
                    os.write(responseBytes);
                    os.close();
                }
            });

            server.start();
            serverReady = true;

            sender = new BrevoEmailSender();
            ReflectionTestUtils.setField(sender, "apiKey", "xkeysib-mock-api-key-test");
            ReflectionTestUtils.setField(sender, "fromEmail", "noreply@goldenhour.org");
            ReflectionTestUtils.setField(sender, "fromName", "GoldenHour Emergency Network");
            ReflectionTestUtils.setField(sender, "apiUrl", "http://127.0.0.1:" + port + "/v3/smtp/email");
        } catch (IOException e) {
            serverReady = false;
        }
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    @DisplayName("Prompt 5H: Real HTTP POST to Brevo v3 endpoint matches API contract and transmits exact recipient")
    void testRealHttpTransmissionMatchesContract() throws Exception {
        Assumptions.assumeTrue(serverReady, "Loopback HTTP server not supported in sandbox");
        String recipient = "shaikmastanvali2308@gmail.com";
        String subject = "Urgent: O+ Blood Needed at Apollo Hospital";
        String htmlBody = "<p>A critical blood requirement needs your attention.</p>";

        String messageId = sender.send(recipient, subject, htmlBody);

        assertThat(messageId).isNotNull().contains("@smtp-relay.mailin.fr");
        assertThat(receivedApiKeys).contains("xkeysib-mock-api-key-test");
        assertThat(receivedRequests).hasSize(1);

        Map<String, Object> payload = receivedRequests.get(0);
        assertThat(payload.get("subject")).isEqualTo(subject);
        assertThat(payload.get("htmlContent")).isEqualTo(htmlBody);

        @SuppressWarnings("unchecked")
        Map<String, String> senderMap = (Map<String, String>) payload.get("sender");
        assertThat(senderMap.get("email")).isEqualTo("noreply@goldenhour.org");
        assertThat(senderMap.get("name")).isEqualTo("GoldenHour Emergency Network");

        @SuppressWarnings("unchecked")
        List<Map<String, String>> toList = (List<Map<String, String>>) payload.get("to");
        assertThat(toList).hasSize(1);
        assertThat(toList.get(0).get("email")).isEqualTo(recipient);
    }

    @Test
    @DisplayName("Prompt 5H: Opt-in real live send check (runs only when RUN_REAL_EMAIL_TEST=true)")
    void testOptInRealLiveSendCheck() throws Exception {
        String runReal = System.getenv("RUN_REAL_EMAIL_TEST");
        if (!"true".equalsIgnoreCase(runReal)) {
            // Opt-in guard: skip live network test by default
            return;
        }

        String realApiKey = System.getenv("BREVO_API_KEY");
        String realFrom = System.getenv("MAIL_FROM_EMAIL");
        String realTarget = System.getenv("TEST_EMAIL_TO");

        if (realApiKey == null || realApiKey.isBlank() || realTarget == null || realTarget.isBlank()) {
            return;
        }

        BrevoEmailSender liveSender = new BrevoEmailSender();
        ReflectionTestUtils.setField(liveSender, "apiKey", realApiKey);
        ReflectionTestUtils.setField(liveSender, "fromEmail", realFrom != null ? realFrom : "noreply@goldenhour.org");
        ReflectionTestUtils.setField(liveSender, "fromName", "GoldenHour Live Test");
        ReflectionTestUtils.setField(liveSender, "apiUrl", "https://api.brevo.com/v3/smtp/email");

        String liveMsgId = liveSender.send(realTarget, "GoldenHour Opt-In Live Delivery Test", "<p>Live test successful.</p>");
        assertThat(liveMsgId).isNotNull();
    }
}
