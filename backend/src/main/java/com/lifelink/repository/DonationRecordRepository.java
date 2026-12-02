package com.lifelink.repository;

import com.lifelink.entity.DonationRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface DonationRecordRepository extends JpaRepository<DonationRecord, Long> {
    
    @Query("select max(dr.donatedAt) from DonationRecord dr where dr.donor.id = :donorId")
    Optional<LocalDate> findLatestDonationDate(@Param("donorId") Long donorId);
    
    boolean existsByDonor_Id(Long donorId);
    
    long countByDonor_Id(Long donorId);
    
    List<DonationRecord> findByDonor_IdOrderByDonatedAtDesc(Long donorId);

    long countByDonatedAtAfter(LocalDateTime since);
}