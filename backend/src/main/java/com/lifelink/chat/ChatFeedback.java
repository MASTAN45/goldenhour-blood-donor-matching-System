package com.lifelink.chat;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "chat_feedback")
public class ChatFeedback {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "message_id", nullable = false, length = 50)
    private String messageId;

    @Column(nullable = false)
    private boolean helpful;

    @Column(length = 500)
    private String comment;

    @Column(name = "user_role", length = 20)
    private String userRole;

    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    public ChatFeedback() {}
    public ChatFeedback(String messageId, boolean helpful, String comment, String userRole) {
        this.messageId = messageId;
        this.helpful = helpful;
        this.comment = comment;
        this.userRole = userRole;
    }

    public Long getId() { return id; }
    public String getMessageId() { return messageId; }
    public boolean isHelpful() { return helpful; }
    public String getComment() { return comment; }
}
