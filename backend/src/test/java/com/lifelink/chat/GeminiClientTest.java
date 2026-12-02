package com.lifelink.chat;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.test.util.ReflectionTestUtils;

import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(value = 10, unit = TimeUnit.SECONDS)
class GeminiClientTest {

    @Test
    @DisplayName("GeminiClient sends x-goog-api-key header, parses candidates[0].content.parts[0].text, and falls back silently on error")
    void callsGeminiEndpointWithHeaderAndParsesAnswer() throws Exception {
        HttpServer server = null;
        try {
            server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        } catch (Exception e) {
            Assumptions.assumeTrue(false, "Loopback HTTP server unavailable: " + e.getMessage());
        }

        AtomicReference<String> receivedKeyHeader = new AtomicReference<>();
        AtomicReference<String> receivedBody = new AtomicReference<>();
        AtomicReference<Integer> statusToReturn = new AtomicReference<>(200);
        AtomicReference<String> responseBodyToReturn = new AtomicReference<>(
            "{\"candidates\":[{\"content\":{\"parts\":[{\"text\":\"Calm answer from Gemini.\"}]}}]}");

        server.createContext("/v1beta/models/gemini-test:generateContent", exchange -> {
            receivedKeyHeader.set(exchange.getRequestHeaders().getFirst("x-goog-api-key"));
            receivedBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            byte[] bytes = responseBodyToReturn.get().getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(statusToReturn.get(), bytes.length);
            try (OutputStream os = exchange.getResponseBody()) {
                os.write(bytes);
            }
        });
        server.start();

        try {
            int port = server.getAddress().getPort();
            GeminiClient client = new GeminiClient();
            ReflectionTestUtils.setField(client, "apiKey", "dummy-key-value");
            ReflectionTestUtils.setField(client, "model", "gemini-test");
            ReflectionTestUtils.setField(client, "dailyCap", 900);
            ReflectionTestUtils.setField(client, "startupCheckEnabled", true);
            ReflectionTestUtils.setField(client, "baseUrl", "http://127.0.0.1:" + port + "/v1beta/models");

            client.init();

            assertTrue(client.isEnabled());
            assertTrue(client.isReachable());
            assertEquals("gemini-test", client.getModel());
            assertEquals("", client.getLastError());

            String reply = client.ask("System knowledge base", "Can I donate after lunch?");
            assertEquals("Calm answer from Gemini.", reply);
            assertEquals("dummy-key-value", receivedKeyHeader.get());
            assertTrue(receivedBody.get().contains("Can I donate after lunch?"));
            assertEquals(1, client.getCallsToday());

            // Error falls back silently (returns null) and records lastError
            statusToReturn.set(500);
            responseBodyToReturn.set("{\"error\":\"internal\"}");
            assertNull(client.ask("System knowledge base", "Second question"));
            assertTrue(client.getLastError().contains("500"));
        } finally {
            server.stop(0);
        }
    }
}
