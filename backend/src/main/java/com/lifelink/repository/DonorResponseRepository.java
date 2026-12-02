package com.lifelink.repository;

import com.lifelink.entity.DonorResponse;
import com.lifelink.entity.DonorResponseStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface DonorResponseRepository extends JpaRepository<DonorResponse, Long> {

    Optional<DonorResponse> findByRequest_IdAndDonor_Id(Long requestId, Long donorId);

    long countByRequest_IdAndStatus(Long requestId, DonorResponseStatus status);

    List<DonorResponse> findByRequest_IdOrderByIdAsc(Long requestId);

    List<DonorResponse> findByDonor_IdAndStatusInOrderByIdDesc(Long donorId, Collection<DonorResponseStatus> statuses);
    
    boolean existsByDonor_IdAndStatusIn(Long donorId, Collection<DonorResponseStatus> statuses);

    List<DonorResponse> findByDonor_IdOrderByIdDesc(Long donorId);

    List<DonorResponse> findByStatus(DonorResponseStatus status);

    @Query("select dr.donor.id from DonorResponse dr where dr.request.id = :rid and dr.status = :status")
    List<Long> findDonorIdsByStatus(@Param("rid") Long requestId, @Param("status") DonorResponseStatus status);

    @Query("select dr from DonorResponse dr where dr.donor.id = :donorId and dr.status = 'ACCEPTED'")
    Optional<DonorResponse> findActiveCommitmentForDonor(@Param("donorId") Long donorId);

    default Optional<DonorResponse> findActiveCommitment(Long donorId) {
        return findActiveCommitmentForDonor(donorId);
    }

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE donor_responses SET status = 'ACCEPTED', responded_at = :now "
            + "WHERE request_id = :rid AND donor_id = :did AND status = 'NOTIFIED'", nativeQuery = true)
    int markAccepted(@Param("rid") Long requestId, @Param("did") Long donorId, @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE donor_responses SET status = 'DECLINED', responded_at = :now "
            + "WHERE request_id = :rid AND donor_id = :did AND status = 'NOTIFIED'", nativeQuery = true)
    int markDeclined(@Param("rid") Long requestId, @Param("did") Long donorId, @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE donor_responses SET status = 'AUTO_CLOSED', responded_at = :now "
            + "WHERE request_id = :rid AND status = 'NOTIFIED'", nativeQuery = true)
    int closeOthers(@Param("rid") Long requestId, @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE donor_responses SET status = 'AUTO_CLOSED', responded_at = :now "
            + "WHERE request_id = :rid AND status IN ('NOTIFIED', 'ACCEPTED')", nativeQuery = true)
    int closeAllForRequest(@Param("rid") Long requestId, @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE donor_responses SET status = 'WITHDRAWN', responded_at = :now "
            + "WHERE request_id = :rid AND donor_id = :did AND status = 'ACCEPTED'", nativeQuery = true)
    int markWithdrawn(@Param("rid") Long requestId, @Param("did") Long donorId, @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE donor_responses SET status = 'NO_SHOW', responded_at = :now "
            + "WHERE id = :responseId AND status = 'ACCEPTED'", nativeQuery = true)
    int markNoShow(@Param("responseId") Long responseId, @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE donor_responses SET status = 'CONFIRMED_DONATED', responded_at = :now "
            + "WHERE id = :responseId AND status = 'ACCEPTED'", nativeQuery = true)
    int markConfirmedDonated(@Param("responseId") Long responseId, @Param("now") LocalDateTime now);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = "UPDATE donor_responses SET status = 'TIMEOUT', responded_at = :now "
            + "WHERE request_id = :rid AND donor_id = :did AND status = 'ACCEPTED'", nativeQuery = true)
    int markTimeout(@Param("rid") Long requestId, @Param("did") Long donorId, @Param("now") LocalDateTime now);
}