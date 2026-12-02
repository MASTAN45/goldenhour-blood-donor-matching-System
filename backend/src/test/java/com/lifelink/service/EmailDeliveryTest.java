package com.lifelink.service;

import com.lifelink.entity.*;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EmailDeliveryTest {

    private final EmailTemplateService templateService = new EmailTemplateService();

    @Test
    @DisplayName("Email templates follow medical-grade standards (no emojis, table-based, 600px max)")
    void testTemplateStandards() {
        User user = User.builder().email("test@example.com").build();
        EmailOutbox outbox = EmailOutbox.builder()
                .emailType(EmailType.DONOR_WELCOME)
                .user(user)
                .build();

        Map<String, String> rendered = templateService.render(outbox, "http://localhost:5173");
        String html = rendered.get("html");
        String text = rendered.get("text");

        assertNotNull(html);
        assertNotNull(text);

        // Check for 600px max width table layout
        assertTrue(html.contains("max-width:600px") || html.contains("width=\"600\""));

        // No emojis allowed
        boolean hasEmoji = html.codePoints().anyMatch(cp ->
                (cp >= 0x1F600 && cp <= 0x1F64F) ||
                (cp >= 0x1F300 && cp <= 0x1F5FF) ||
                (cp >= 0x1F680 && cp <= 0x1F6FF) ||
                (cp >= 0x2600 && cp <= 0x26FF)   ||
                (cp >= 0x2700 && cp <= 0x27BF)
        );
        assertFalse(hasEmoji, "Template HTML must not contain emojis");

        // Calm subject line
        assertFalse(rendered.get("subject").contains("!"));
    }

    @Test
    @DisplayName("Password reset email template includes token URL placeholder")
    void testPasswordResetTemplate() {
        User user = User.builder().email("test@example.com").build();
        EmailOutbox outbox = EmailOutbox.builder()
                .emailType(EmailType.PASSWORD_RESET_REQUEST)
                .user(user)
                .build();

        Map<String, String> rendered = templateService.render(outbox, "http://localhost:5173");
        assertTrue(rendered.get("html").contains("{{RESET_URL}}"));
        assertTrue(rendered.get("text").contains("{{RESET_URL}}"));
        assertFalse(rendered.get("subject").contains("!"));
    }

    @Test
    @DisplayName("EmailDailyBudget calculates remaining count and restricts sends when exhausted")
    void testDailyBudgetLogic() {
        EmailDailyBudget budget = EmailDailyBudget.builder()
                .budgetDate(LocalDate.now())
                .dailyLimit(250)
                .sentCount(240)
                .reservedCount(5)
                .build();

        assertEquals(5, budget.remaining());
        assertTrue(budget.canSend());

        budget.setSentCount(245);
        assertEquals(0, budget.remaining());
        assertFalse(budget.canSend());
    }
}
