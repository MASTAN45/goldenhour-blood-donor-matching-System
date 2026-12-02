package com.lifelink.repository;

import com.lifelink.entity.AdminRecoveryCode;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AdminRecoveryCodeRepository extends JpaRepository<AdminRecoveryCode, Long> {
    long countByUserIdAndUsedAtIsNull(Long userId);

    Optional<AdminRecoveryCode> findByUserIdAndCodeHashAndUsedAtIsNull(Long userId, String codeHash);

    void deleteByUserId(Long userId);
}
