package com.lifelink.repository;

import com.lifelink.entity.Hospital;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;
import java.util.List;
import java.util.Optional;

@Repository
public interface HospitalRepository extends JpaRepository<Hospital, Long> {
    @EntityGraph(attributePaths = {"user"})
    Optional<Hospital> findFirstByUser_Id(Long userId);
    
    Optional<Hospital> findByRegistrationNo(String registrationNo);
    boolean existsByRegistrationNo(String registrationNo);
        Optional<Hospital> findByNameAndCity(String name, String city);
    boolean existsByNameIgnoreCaseAndCityIgnoreCase(String name, String city);
    boolean existsByNameIgnoreCaseAndCityIgnoreCaseAndIdNot(String name, String city, Long id);
    boolean existsByPhoneAndIdNot(String phone, Long id);
    boolean existsByRegistrationNoAndIdNot(String registrationNo, Long id);

    @Query("select h from Hospital h join fetch h.user order by h.id desc")
    List<Hospital> findAllWithUser();

    long countByVerifiedFalseAndRejectionReasonIsNull();
    @Query("""
        SELECT h FROM Hospital h
        WHERE h.verified = true
        AND h.latitude BETWEEN :minLat AND :maxLat
        AND h.longitude BETWEEN :minLon AND :maxLon
        AND (6371 * acos(cos(radians(:lat)) * cos(radians(h.latitude)) * cos(radians(h.longitude) - radians(:lon)) + sin(radians(:lat)) * sin(radians(h.latitude)))) <= :radiusKm
        ORDER BY (6371 * acos(cos(radians(:lat)) * cos(radians(h.latitude)) * cos(radians(h.longitude) - radians(:lon)) + sin(radians(:lat)) * sin(radians(h.latitude))))
        LIMIT 100
        """)
    List<Hospital> findNearbyVerified(Double lat, Double lon, Double minLat, Double maxLat, Double minLon, Double maxLon, Double radiusKm);
}