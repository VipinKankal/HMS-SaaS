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
    long countByRoomId(UUID roomId);
    long countByRoomIdAndStatus(UUID roomId, String status);
    long countByRoomIdAndDeletedAtIsNull(UUID roomId);
    long countByRoomIdAndStatusAndDeletedAtIsNull(UUID roomId, String status);
    long countByWardIdAndDeletedAtIsNull(UUID wardId);
    long countByWardIdAndStatusAndDeletedAtIsNull(UUID wardId, String status);
    boolean existsByRoomId(UUID roomId);
    boolean existsByRoomIdAndDeletedAtIsNull(UUID roomId);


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

    @Query("select count(b) > 0 from Bed b where b.branchId = :branch and lower(trim(b.bedNumber)) = lower(:number) and (:excluded is null or b.id <> :excluded)")
    boolean numberExists(@Param("branch") UUID branch, @Param("number") String number, @Param("excluded") UUID excluded);

    @Query("""
            select b from Bed b
            where b.organizationId = :org and b.branchId = :branch
              and b.deletedAt is null
              and (:ward is null or b.wardId = :ward)
              and (:room is null or b.roomId = :room)
              and (:status is null or b.status = :status)
              and (:type is null or b.bedType = :type)
              and (:active is null or b.active = :active)
              and (cast(:search as string) is null
                   or locate(lower(cast(:search as string)), lower(b.bedNumber)) > 0)
            """)
    Page<Bed> searchInventory(@Param("org") UUID org, @Param("branch") UUID branch,
            @Param("ward") UUID ward, @Param("room") UUID room, @Param("status") String status,
            @Param("type") String type, @Param("active") Boolean active, @Param("search") String search, Pageable pageable);

    @Query("""
            select b from Bed b
            where b.organizationId = :organizationId
              and b.deletedAt is null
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
