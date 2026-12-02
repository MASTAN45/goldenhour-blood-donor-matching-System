package com.lifelink.repository;

import com.lifelink.entity.CsvImportJob;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CsvImportJobRepository extends JpaRepository<CsvImportJob, Long> {
    Optional<CsvImportJob> findByIdAndAdminUser_Id(Long id, Long adminUserId);
    List<CsvImportJob> findByAdminUser_IdOrderByCreatedAtDesc(Long adminUserId);
}
