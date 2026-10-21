package com.hms.modules.ipd.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

import com.hms.modules.ipd.entity.Bed;
public interface BedRepository extends JpaRepository<Bed, UUID> {

    Page<Bed> findByRoomId(UUID roomId, Pageable pageable);

    Page<Bed> findByRoomIdAndStatus(UUID roomId, String status, Pageable pageable);

    Page<Bed> findByWardId(UUID wardId, Pageable pageable);

    Page<Bed> findByWardIdAndStatus(UUID wardId, String status, Pageable pageable);

    Page<Bed> findByStatus(String status, Pageable pageable);

    boolean existsByRoomIdAndBedNumberIgnoreCase(UUID roomId, String bedNumber);

    boolean existsByRoomIdAndBedNumberIgnoreCaseAndIdNot(UUID roomId, String bedNumber, UUID id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Bed b where b.id = :id")
    Optional<Bed> findForUpdate(@Param("id") UUID id);

    @Query("""
            select b from Bed b
            where b.organizationId = :organizationId
              and (:branchId is null or b.branchId = :branchId)
              and (:wardId is null or b.wardId = :wardId)
              and (:roomId is null or b.roomId = :roomId)
              and (:status is null or b.status = :status)
            """)
    Page<Bed> searchByOrgAndBranch(@Param("organizationId") UUID organizationId,
                                   @Param("branchId") UUID branchId,
                                   @Param("wardId") UUID wardId,
                                   @Param("roomId") UUID roomId,
                                   @Param("status") String status,
                                   Pageable pageable);

    @Query("""
            select b.status, count(b) from Bed b
            where b.organizationId = :organizationId
              and (:branchId is null or b.branchId = :branchId)
            group by b.status
            """)
    java.util.List<Object[]> countStatusForOwner(@Param("organizationId") UUID organizationId,
                                                 @Param("branchId") UUID branchId);
}
