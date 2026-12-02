package com.lifelink.realtime;

import com.lifelink.security.AuthUser;
import com.lifelink.security.JwtService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Authenticates the STOMP CONNECT frame with the JWT, enforces per-session rate limits, and restricts subscriptions to private user queues. */
@Component
@RequiredArgsConstructor
public class StompAuthInterceptor implements ChannelInterceptor {
    private final JwtService jwt;

    @Value("${lifelink.ws.rate-limit-per-minute:30}")
    private int maxFramesPerMinute = 30;

    private final Map<String, Deque<Long>> sessionFrames = new ConcurrentHashMap<>();

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor acc = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (acc == null || acc.getCommand() == null) {
            return message;
        }
        if (!StompCommand.DISCONNECT.equals(acc.getCommand())) {
            enforceRateLimit(acc);
        } else if (acc.getSessionId() != null) {
            sessionFrames.remove(acc.getSessionId());
        }

        if (StompCommand.CONNECT.equals(acc.getCommand())) {
            String header = acc.getFirstNativeHeader("Authorization");
            if (header == null || !header.startsWith("Bearer ")) {
                throw new MessagingException("Missing token");
            }
            AuthUser u;
            try {
                u = jwt.parse(header.substring(7));
            } catch (Exception e) {
                throw new MessagingException("Invalid or expired token");
            }
            acc.setUser(new StompUser(String.valueOf(u.id())));
        } else if (StompCommand.SUBSCRIBE.equals(acc.getCommand())) {
            String dest = acc.getDestination();
            if (dest == null || !dest.startsWith("/user/queue/")) {
                throw new MessagingException("Subscription not allowed");
            }
        }
        return message;
    }

    private void enforceRateLimit(StompHeaderAccessor acc) {
        String key;
        if (acc.getSessionId() != null && !acc.getSessionId().isBlank()) {
            key = "sess:" + acc.getSessionId();
        } else if (acc.getUser() != null && acc.getUser().getName() != null) {
            key = "user:" + acc.getUser().getName();
        } else {
            key = "sess:anonymous";
        }
        if (sessionFrames.size() > 10000) {
            sessionFrames.clear();
        }
        long now = Instant.now().getEpochSecond();
        Deque<Long> hits = sessionFrames.computeIfAbsent(key, k -> new ArrayDeque<>());
        synchronized (hits) {
            while (!hits.isEmpty() && now - hits.peekFirst() >= 60) {
                hits.pollFirst();
            }
            if (hits.size() >= maxFramesPerMinute) {
                throw new MessagingException("WebSocket rate limit exceeded");
            }
            hits.addLast(now);
        }
    }
}