package com.lifelink.repository;

import com.lifelink.entity.BloodRequest;
import com.lifelink.entity.RequestStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.Query;

@Repository
public interface BloodRequestRepository extends JpaRepository<BloodRequest, Long> {

    List<BloodRequest> findByRequester_IdOrderByCreatedAtDesc(Long requesterId);

    @Query("select r from BloodRequest r join fetch r.hospital join fetch r.requester order by r.id desc")
    List<BloodRequest> findAllWithHospital();

    long countByHospital_Id(Long hospitalId);

    long countByHospital_IdAndStatusIn(Long hospitalId, Collection<RequestStatus> statuses);

    long countByStatusIn(Collection<RequestStatus> statuses);

    List<BloodRequest> findByStatusInAndExpiresAtAfter(Collection<RequestStatus> statuses, LocalDateTime now);

    List<BloodRequest> findByStatusInAndExpiresAtBefore(Collection<RequestStatus> statuses, LocalDateTime now);

    /**
     * Atomically claims one unit. The database is the final arbiter: the WHERE clause
     * guarantees units_accepted never exceeds units_needed, even with many concurrent callers.
     * MySQL evaluates SET assignments left to right, so status is set BEFORE units_accepted is incremented.
     * Returns 1 if a slot was claimed, 0 if the request is full, closed or expired.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE blood_requests "
            + "SET status = CASE WHEN units_accepted + 1 >= units_needed THEN 'FILLED' ELSE 'PARTIALLY_FILLED' END, "
            + "units_accepted = units_accepted + 1, "
            + "version = version + 1 "
            + "WHERE id = :id AND units_accepted < units_needed "
            + "AND status IN ('OPEN','PARTIALLY_FILLED') AND expires_at > :now",
            nativeQuery = true)
    int claimSlot(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE blood_requests SET status = 'EXPIRED', version = version + 1 "
            + "WHERE status IN ('OPEN','PARTIALLY_FILLED') AND expires_at <= :now", nativeQuery = true)
    int expireOverdue(@Param("now") LocalDateTime now);

    /**
     * Atomically releases one slot and recomputes status.
     * A FILLED request goes back to PARTIALLY_FILLED or OPEN unless expired.
     * MySQL evaluates SET left to right.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE blood_requests "
            + "SET status = CASE "
            + "  WHEN expires_at <= :now THEN 'EXPIRED' "
            + "  WHEN units_accepted - 1 = 0 THEN 'OPEN' "
            + "  WHEN units_accepted - 1 < units_needed THEN 'PARTIALLY_FILLED' "
            + "  ELSE status END, "
            + "units_accepted = GREATEST(0, units_accepted - 1), "
            + "version = version + 1 "
            + "WHERE id = :id AND units_accepted > 0",
            nativeQuery = true)
    int releaseSlot(@Param("id") Long id, @Param("now") LocalDateTime now);

    @Query("select count(dr) from DonorResponse dr where dr.request.id = :rid and dr.status = 'CONFIRMED_DONATED'")
    long countConfirmedDonations(@Param("rid") Long requestId);
    @Query("""
        SELECT r FROM BloodRequest r
        JOIN FETCH r.requester
        WHERE r.requester.id IN :requesterIds
        AND r.status IN (com.lifelink.entity.RequestStatus.OPEN, com.lifelink.entity.RequestStatus.PARTIALLY_FILLED)
        ORDER BY r.urgency DESC, r.createdAt DESC
        """)
    List<BloodRequest> findOpenRequestsForHospitals(List<Long> requesterIds);
}