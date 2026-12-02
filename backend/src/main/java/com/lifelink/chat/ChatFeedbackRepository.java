package com.lifelink.chat;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatFeedbackRepository extends JpaRepository<ChatFeedback, Long> {
    long countByHelpfulTrue();
    long countByHelpfulFalse();
}
