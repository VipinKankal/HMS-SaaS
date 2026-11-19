package com.hms.modules.ipd.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

import com.hms.modules.ipd.entity.Room;
public interface RoomRepository extends JpaRepository<Room, UUID> {
    boolean existsByWardIdAndDeletedAtIsNull(UUID wardId);
    long countByWardIdAndDeletedAtIsNull(UUID wardId);
    long countByWardIdAndStatusAndDeletedAtIsNull(UUID wardId, String status);
    @org.springframework.data.jpa.repository.Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from Room e where e.id = :id")
    java.util.Optional<Room> findForUpdate(@Param("id") UUID id);


    Page<Room> findByWardId(UUID wardId, Pageable pageable);

    Page<Room> findByWardIdAndStatus(UUID wardId, String status, Pageable pageable);

    Page<Room> findByStatus(String status, Pageable pageable);

    boolean existsByWardIdAndRoomNumberIgnoreCase(UUID wardId, String roomNumber);

    boolean existsByWardIdAndRoomNumberIgnoreCaseAndIdNot(UUID wardId, String roomNumber, UUID id);

    @Query("""
            select r from Room r
            where r.organizationId = :organizationId
              and r.deletedAt is null
              and (:branchId is null or r.branchId = :branchId)
              and (:wardId is null or r.wardId = :wardId)
              and (:status is null or r.status = :status)
              and (:roomType is null or r.roomType = :roomType)
              and (cast(:search as string) is null or locate(lower(cast(:search as string)), lower(r.roomNumber)) > 0
                   or locate(lower(cast(:search as string)), lower(coalesce(r.roomName, ''))) > 0)
            """)
    Page<Room> searchByOrgAndBranch(@Param("organizationId") UUID organizationId,
                                    @Param("branchId") UUID branchId,
                                    @Param("wardId") UUID wardId,
                                    @Param("status") String status,
                                    @Param("roomType") String roomType,
                                    @Param("search") String search,
                                    Pageable pageable);

    default Page<Room> searchByOrgAndBranch(UUID organizationId, UUID branchId, UUID wardId,
                                             String status, Pageable pageable) {
        return searchByOrgAndBranch(organizationId, branchId, wardId, status, null, null, pageable);
    }
}
