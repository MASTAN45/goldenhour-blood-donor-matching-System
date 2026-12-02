package com.lifelink.chat;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "chat_unanswered")
public class ChatUnanswered {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 500)
    private String question;

    @Column(name = "user_role", nullable = false, length = 20)
    private String userRole;

    @Column(name = "created_at")
    private Instant createdAt = Instant.now();

    @Column
    private boolean resolved = false;

    public ChatUnanswered() {}
    public ChatUnanswered(String question, String userRole) {
        this.question = question.length() > 500 ? question.substring(0, 500) : question;
        this.userRole = userRole;
    }

    public Long getId() { return id; }
    public String getQuestion() { return question; }
    public String getUserRole() { return userRole; }
    public Instant getCreatedAt() { return createdAt; }
    public boolean isResolved() { return resolved; }
    public void setResolved(boolean resolved) { this.resolved = resolved; }
}
