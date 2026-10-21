package com.hms.modules.ipd.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

import com.hms.modules.ipd.entity.Room;
public interface RoomRepository extends JpaRepository<Room, UUID> {

    Page<Room> findByWardId(UUID wardId, Pageable pageable);

    Page<Room> findByWardIdAndStatus(UUID wardId, String status, Pageable pageable);

    Page<Room> findByStatus(String status, Pageable pageable);

    boolean existsByWardIdAndRoomNumberIgnoreCase(UUID wardId, String roomNumber);

    boolean existsByWardIdAndRoomNumberIgnoreCaseAndIdNot(UUID wardId, String roomNumber, UUID id);

    @Query("""
            select r from Room r
            where r.organizationId = :organizationId
              and (:branchId is null or r.branchId = :branchId)
              and (:wardId is null or r.wardId = :wardId)
              and (:status is null or r.status = :status)
            """)
    Page<Room> searchByOrgAndBranch(@Param("organizationId") UUID organizationId,
                                    @Param("branchId") UUID branchId,
                                    @Param("wardId") UUID wardId,
                                    @Param("status") String status,
                                    Pageable pageable);
}
