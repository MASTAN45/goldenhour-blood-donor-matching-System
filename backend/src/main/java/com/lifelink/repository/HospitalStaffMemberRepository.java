package com.lifelink.repository;

import com.lifelink.entity.HospitalStaffMember;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface HospitalStaffMemberRepository extends JpaRepository<HospitalStaffMember, Long> {
    List<HospitalStaffMember> findByHospital_IdOrderByIdAsc(Long hospitalId);
    long countByHospital_Id(Long hospitalId);
    Optional<HospitalStaffMember> findByIdAndHospital_Id(Long id, Long hospitalId);
}
