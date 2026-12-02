package com.lifelink.chat;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatUnansweredRepository extends JpaRepository<ChatUnanswered, Long> {
    Page<ChatUnanswered> findByResolvedFalseOrderByCreatedAtDesc(Pageable pageable);
    long countByResolvedFalse();
}
