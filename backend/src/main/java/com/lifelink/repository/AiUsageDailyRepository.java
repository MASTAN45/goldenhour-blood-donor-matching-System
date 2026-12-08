package com.lifelink.repository;

import com.lifelink.entity.AiUsageDaily;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@Repository
public interface AiUsageDailyRepository extends JpaRepository<AiUsageDaily, Long> {
    
    Optional<AiUsageDaily> findByUsageDate(LocalDate date);
    
    List<AiUsageDaily> findByUsageDateBetweenOrderByUsageDateDesc(LocalDate startDate, LocalDate endDate);
    
    @Query("SELECT COALESCE(SUM(u.totalTokens), 0) FROM AiUsageDaily u WHERE u.usageDate BETWEEN :startDate AND :endDate")
    Long sumTokensBetweenDates(LocalDate startDate, LocalDate endDate);
    
    @Query("SELECT COALESCE(SUM(u.totalRequests), 0) FROM AiUsageDaily u WHERE u.usageDate BETWEEN :startDate AND :endDate")
    Long sumRequestsBetweenDates(LocalDate startDate, LocalDate endDate);
    
    /**
     * Atomically reserve tokens if quota allows.
     * Returns 1 if successful (row updated), 0 if quota would be exceeded.
     * TiDB-safe: conditional UPDATE checks limit in WHERE clause.
     */
    @Modifying
    @Query(value = "UPDATE ai_usage_daily SET total_tokens = total_tokens + :reserve, total_requests = total_requests + 1, updated_at = NOW(6) " +
                   "WHERE usage_date = :date AND total_tokens + :reserve <= :limit AND total_requests < :requestLimit", 
           nativeQuery = true)
    int reserveTokensAtomic(@Param("date") LocalDate date, 
                           @Param("reserve") long reserve, 
                           @Param("limit") long limit,
                           @Param("requestLimit") long requestLimit);
}