package com.lifelink.repository;

import com.lifelink.entity.PasswordResetAudit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;
import java.util.List;

@Repository
public interface PasswordResetAuditRepository extends JpaRepository<PasswordResetAudit, Long> {

    List<PasswordResetAudit> findTop50ByOrderByCreatedAtDesc();

    List<PasswordResetAudit> findByEmailIgnoreCaseOrderByCreatedAtDesc(String email);
}
