package com.lifelink.repository;

import com.lifelink.entity.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {

    Optional<PasswordResetToken> findByTokenHash(String tokenHash);

    @Query("SELECT COUNT(t) FROM PasswordResetToken t WHERE t.user.id = :userId AND t.createdAt >= :since")
    long countByUserIdSince(@Param("userId") Long userId, @Param("since") LocalDateTime since);

    @Query("SELECT COUNT(t) FROM PasswordResetToken t WHERE t.ipAddress = :ip AND t.createdAt >= :since")
    long countByIpSince(@Param("ip") String ip, @Param("since") LocalDateTime since);

    @Query("SELECT COUNT(t) FROM PasswordResetToken t WHERE t.createdAt >= :since")
    long countAllSince(@Param("since") LocalDateTime since);

    List<PasswordResetToken> findByUser_IdAndUsedAtIsNullAndExpiresAtAfter(Long userId, LocalDateTime now);

    @Query("SELECT t FROM PasswordResetToken t WHERE t.user.id = :userId ORDER BY t.createdAt DESC")
    List<PasswordResetToken> findRecentByUserId(@Param("userId") Long userId);

    @Modifying
    @Query("DELETE FROM PasswordResetToken t WHERE t.expiresAt < :cutoff")
    int deleteExpiredBefore(@Param("cutoff") LocalDateTime cutoff);
}
