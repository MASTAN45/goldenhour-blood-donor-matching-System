package com.lifelink.chat;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public class ChatDtos {

    public record ChatRequest(
        @NotBlank @Size(max = 500) String message
    ) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record ChatResponse(
        String id,
        String reply,
        String source,
        List<String> suggestions,
        List<ActionChip> actions,
        @JsonProperty("answer_short") String answerShort,
        @JsonProperty("faq_id") String faqId
    ) {
        public ChatResponse(String id, String reply, String source, List<String> suggestions, List<ActionChip> actions) {
            this(id, reply, source, suggestions, actions, null, null);
        }
    }

    public record ActionChip(String label, String route) {}

    public record FeedbackRequest(
        @NotBlank String messageId,
        boolean helpful,
        @Size(max = 500) String comment
    ) {}

    public record FaqEntry(
        String id,
        String category,
        List<String> roles,
        String question,
        List<String> keywords,
        String answer,
        @JsonProperty("answer_short") String answerShort,
        List<FaqLink> links
    ) {
        public FaqEntry(String id, String category, List<String> roles, String question, List<String> keywords, String answer, List<FaqLink> links) {
            this(id, category, roles, question, keywords, answer, null, links);
        }
    }

    public record FaqLink(String label, String url) {}

    public record UnansweredQuestionView(
        Long id,
        String question,
        String userRole,
        boolean resolved,
        Instant createdAt
    ) {}
}
