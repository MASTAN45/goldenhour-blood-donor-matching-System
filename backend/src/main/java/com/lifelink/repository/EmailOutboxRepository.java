package com.lifelink.repository;

import com.lifelink.entity.EmailOutbox;
import com.lifelink.entity.EmailStatus;
import com.lifelink.entity.EmailType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface EmailOutboxRepository extends JpaRepository<EmailOutbox, Long> {
    
    Optional<EmailOutbox> findByUser_IdAndEmailTypeAndRequest_Id(Long userId, EmailType emailType, Long requestId);
    List<EmailOutbox> findByUser_IdAndEmailType(Long userId, EmailType emailType);
    
@Query("SELECT e FROM EmailOutbox e JOIN FETCH e.user")
    List<EmailOutbox> findAllWithUser();
    
@Query("SELECT e FROM EmailOutbox e LEFT JOIN e.request r WHERE e.status = :status AND e.attempts < 5 " +
           "AND (e.nextAttemptAt IS NULL OR e.nextAttemptAt <= :now) " +
           "ORDER BY CASE WHEN e.emailType = 'PASSWORD_RESET_REQUEST' THEN 0 " +
           "              WHEN r.urgency = 'CRITICAL' THEN 1 " +
           "              WHEN r.urgency = 'URGENT' THEN 2 " +
           "              ELSE 3 END ASC, " +
           "e.createdAt ASC")
    List<EmailOutbox> findPendingEmailsOrderedByPriority(
            @Param("status") EmailStatus status,
            @Param("now") LocalDateTime now);

    default List<EmailOutbox> findPendingEmailsOrderedByPriority(EmailStatus status) {
        return findPendingEmailsOrderedByPriority(status, LocalDateTime.now());
    }
    
    @Query("SELECT COUNT(e) FROM EmailOutbox e WHERE e.status = 'SENT' " +
           "AND e.sentAt >= :since")
    long countSentEmailsSince(@Param("since") LocalDateTime since);
    
    @Query("SELECT COUNT(e) FROM EmailOutbox e WHERE e.user.id = :userId " +
           "AND e.emailType = :emailType AND e.status = 'SENT' " +
           "AND e.sentAt >= :since")
    long countSentEmailsByUserAndTypeSince(
        @Param("userId") Long userId,
        @Param("emailType") EmailType emailType,
        @Param("since") LocalDateTime since
    );
    
    @Query("SELECT COUNT(e) FROM EmailOutbox e WHERE e.user.id = :userId " +
           "AND e.emailType IN :types AND e.status = 'SENT' " +
           "AND e.sentAt >= :since")
    long countRequestAlertsSince(
        @Param("userId") Long userId,
        @Param("types") List<EmailType> types,
        @Param("since") LocalDateTime since
    );

    long countByStatus(EmailStatus status);

    long countByStatusAndCreatedAtBefore(EmailStatus status, LocalDateTime before);

    @Query("SELECT COUNT(e) FROM EmailOutbox e WHERE e.status = 'FAILED' AND e.createdAt >= :since")
    long countFailedSince(@Param("since") LocalDateTime since);

    boolean existsByStatusAndCreatedAtBefore(EmailStatus status, LocalDateTime before);

    @Modifying
    @Query("DELETE FROM EmailOutbox e WHERE e.status IN :statuses AND e.createdAt < :cutoff")
    int deleteByStatusInAndCreatedAtBefore(@Param("statuses") List<EmailStatus> statuses, @Param("cutoff") LocalDateTime cutoff);
}
