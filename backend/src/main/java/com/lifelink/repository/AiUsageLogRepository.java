package com.lifelink.repository;

import com.lifelink.entity.AiUsageLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;

@Repository
public interface AiUsageLogRepository extends JpaRepository<AiUsageLog, Long> {
    
    List<AiUsageLog> findByCreatedAtBetweenOrderByCreatedAtDesc(Instant startTime, Instant endTime);
    
    @Query("SELECT COUNT(u) FROM AiUsageLog u WHERE u.createdAt BETWEEN :startTime AND :endTime AND u.status = 'SUCCESS'")
    Long countSuccessfulBetweenTimes(@Param("startTime") Instant startTime, @Param("endTime") Instant endTime);
    
    @Query("SELECT COUNT(u) FROM AiUsageLog u WHERE u.createdAt BETWEEN :startTime AND :endTime AND u.status = 'RATE_LIMITED'")
    Long countRateLimitedBetweenTimes(@Param("startTime") Instant startTime, @Param("endTime") Instant endTime);
}