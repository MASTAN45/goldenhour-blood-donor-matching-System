package com.lifelink.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifelink.exception.ApiError;
import jakarta.servlet.*;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
@Order(1)
public class RateLimitFilter implements Filter {
    @Value("${lifelink.rate-limit.enabled:true}")
    private boolean enabled;

    @Value("${server.forward-headers-strategy:none}")
    private String forwardHeadersStrategy;

    private JwtService jwtService;
    private ObjectMapper objectMapper = new ObjectMapper();

    @Autowired(required = false)
    public void setJwtService(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Autowired(required = false)
    public void setObjectMapper(ObjectMapper objectMapper) {
        if (objectMapper != null) {
            this.objectMapper = objectMapper;
        }
    }

    private final Map<String, WindowData> windows = new ConcurrentHashMap<>();
    private final Map<String, WindowData> authFailures = new ConcurrentHashMap<>();

    public void resetBuckets() {
        windows.clear();
        authFailures.clear();
    }

    @Override
    public void doFilter(ServletRequest req, ServletResponse resp, FilterChain chain)
            throws IOException, ServletException {
        if (!enabled || !(req instanceof HttpServletRequest http && resp instanceof HttpServletResponse httpResp)) {
            chain.doFilter(req, resp);
            return;
        }
        String path = http.getRequestURI();
        String method = http.getMethod();
        String clientIp = getClientAddress(http);
        String userKey = resolveUserIdKey(http);

        if (windows.size() > 100000) windows.clear();
        if (authFailures.size() > 100000) authFailures.clear();

        RateLimitRule rule = getRule(path, method, clientIp, userKey);
        if (rule != null) {
            String key = rule.keyFor(clientIp);
            if (!allow(key, rule)) {
                sendRateLimitError(httpResp, rule.windowSeconds);
                return;
            }
        }
        chain.doFilter(req, resp);
    }

    private String resolveUserIdKey(HttpServletRequest http) {
        Object attr = http.getAttribute("userId");
        if (attr != null) {
            return String.valueOf(attr);
        }
        String header = http.getHeader("Authorization");
        if (jwtService != null && header != null && header.startsWith("Bearer ")) {
            try {
                AuthUser user = jwtService.parse(header.substring(7).trim());
                if (user != null && user.id() != null) {
                    http.setAttribute("userId", String.valueOf(user.id()));
                    return String.valueOf(user.id());
                }
            } catch (Exception ignored) {
                // Invalid/expired tokens fall back safely to client IP rate limiting.
            }
        }
        return null;
    }

    private RateLimitRule getRule(String path, String method, String clientIp, String userKey) {
        if (path.equals("/api/v1/auth/login") && method.equals("POST")) {
            return new RateLimitRule("login-ip", 10, 60, clientIp);
        }
        if (path.startsWith("/api/v1/auth/register") && method.equals("POST")) {
            return new RateLimitRule("register-ip", 5, 600, clientIp);
        }
        if ((path.equals("/api/v1/auth/password/forgot") || path.equals("/api/v1/auth/forgot-password"))
                && method.equals("POST")) {
            return new RateLimitRule("forgot-pw-ip", 10, 3600, clientIp);
        }
        if (path.equals("/api/v1/auth/refresh") && method.equals("POST")) {
            return new RateLimitRule("refresh", 30, 60, userKey != null ? userKey : clientIp);
        }
        if (path.equals("/api/v1/auth/availability")) {
            return new RateLimitRule("availability", 40, 60, clientIp);
        }
        if (path.equals("/api/v1/client-errors") && method.equals("POST")) {
            return new RateLimitRule("client-errors", 10, 60, clientIp);
        }
        if (path.startsWith("/api/v1/geo")) {
            return new RateLimitRule("geo", 20, 60, clientIp);
        }
        if (path.equals("/api/v1/donors/me/availability") && method.equals("PUT")) {
            return new RateLimitRule("donor-availability", 40, 60, userKey != null ? userKey : clientIp);
        }
        if (path.matches("/api/v1/requests/\\d+/accept") && method.equals("POST")) {
            return new RateLimitRule("accept", 30, 60, userKey != null ? userKey : clientIp);
        }
        if (path.equals("/api/v1/requests") && method.equals("POST")) {
            return new RateLimitRule("create-request", 10, 3600, userKey != null ? userKey : clientIp);
        }
        if (path.startsWith("/api/v1/admin/export/")) {
            return new RateLimitRule("admin-export", 10, 3600, userKey != null ? userKey : clientIp);
        }
        if (path.equals("/api/v1/admin/step-up") && method.equals("POST")) {
            return new RateLimitRule("admin-step-up", 10, 60, userKey != null ? userKey : clientIp);
        }
        if (path.startsWith("/api/v1/admin/")) {
            return new RateLimitRule("admin", 60, 60, userKey != null ? userKey : clientIp);
        }
        return null;
    }

    private boolean allow(String key, RateLimitRule rule) {
        long now = Instant.now().getEpochSecond();
        WindowData data = windows.computeIfAbsent(key, k -> new WindowData());
        synchronized (data) {
            data.hits.removeIf(ts -> now - ts > rule.windowSeconds);
            if (data.hits.size() >= rule.maxRequests) return false;
            data.hits.add(now);
            return true;
        }
    }

    public boolean recordAuthFailure(String email, String clientIp) {
        String key = "auth-fail:" + email + ":" + clientIp;
        long now = Instant.now().getEpochSecond();
        WindowData data = authFailures.computeIfAbsent(key, k -> new WindowData());
        synchronized (data) {
            data.hits.removeIf(ts -> now - ts > 900);
            if (data.hits.size() >= 5) return false;
            data.hits.add(now);
            return true;
        }
    }

    private String getClientAddress(HttpServletRequest req) {
        if ("framework".equals(forwardHeadersStrategy)) {
            String forwarded = req.getHeader("X-Forwarded-For");
            if (forwarded != null && !forwarded.isBlank()) {
                return forwarded.split(",")[0].trim();
            }
        }
        return req.getRemoteAddr();
    }

    private void sendRateLimitError(HttpServletResponse resp, int retryAfter) throws IOException {
        resp.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
        resp.setHeader("Retry-After", String.valueOf(retryAfter));
        resp.setContentType("application/json");
        resp.setCharacterEncoding("UTF-8");
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", Instant.now().toString());
        body.put("status", HttpStatus.TOO_MANY_REQUESTS.value());
        body.put("code", "TOO_MANY_REQUESTS");
        body.put("error", "TOO_MANY_REQUESTS");
        body.put("message", "Rate limit exceeded. Retry after " + retryAfter + " seconds.");
        body.put("details", Map.of("retryAfterSeconds", String.valueOf(retryAfter)));
        resp.getWriter().write(objectMapper.writeValueAsString(body));
    }

    private record RateLimitRule(String name, int maxRequests, int windowSeconds, String keyPart) {
        String keyFor(String clientIp) {
            return name + ":" + (keyPart != null ? keyPart : clientIp);
        }
    }

    private static class WindowData {
        final Deque<Long> hits = new ArrayDeque<>();
    }
}
