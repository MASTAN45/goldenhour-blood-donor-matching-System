package com.lifelink.realtime;

import com.lifelink.security.JwtService;
import com.lifelink.entity.Role;
import com.lifelink.entity.User;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessagingException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StompAuthInterceptorRateLimitTest {

    private final JwtService jwt = new JwtService(
            "test-secret-key-min-256-bits-for-unit-testing-purposes-must-be-long-enough-32-bytes",
            900000L,
            2592000000L
    );

    @Test
    void enforcesPerSessionStompFrameRateLimit() {
        StompAuthInterceptor interceptor = new StompAuthInterceptor(jwt);
        User u = User.builder().id(99L).email("donor@gmail.com").role(Role.DONOR).build();
        String token = jwt.generateAccessToken(u);

        StompHeaderAccessor connectAcc = StompHeaderAccessor.create(StompCommand.CONNECT);
        connectAcc.setSessionId("ws-sess-1");
        connectAcc.setLeaveMutable(true);
        connectAcc.addNativeHeader("Authorization", "Bearer " + token);
        Message<?> connectMsg = MessageBuilder.createMessage(new byte[0], connectAcc.getMessageHeaders());
        assertThat(interceptor.preSend(connectMsg, null)).isNotNull();

        for (int i = 0; i < 29; i++) {
            StompHeaderAccessor sub = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
            sub.setSessionId("ws-sess-1");
            sub.setLeaveMutable(true);
            sub.setUser(new StompUser("99"));
            sub.setDestination("/user/queue/alerts");
            interceptor.preSend(MessageBuilder.createMessage(new byte[0], sub.getMessageHeaders()), null);
        }

        StompHeaderAccessor overLimit = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        overLimit.setSessionId("ws-sess-1");
        overLimit.setLeaveMutable(true);
        overLimit.setUser(new StompUser("99"));
        overLimit.setDestination("/user/queue/alerts");

        assertThatThrownBy(() -> interceptor.preSend(
                MessageBuilder.createMessage(new byte[0], overLimit.getMessageHeaders()), null))
                .isInstanceOf(MessagingException.class)
                .hasMessageContaining("rate limit");
    }
}
