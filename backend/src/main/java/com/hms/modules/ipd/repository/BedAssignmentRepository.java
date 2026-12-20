package com.hms.modules.ipd.repository;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.ipd.entity.BedAssignment;
public interface BedAssignmentRepository extends JpaRepository<BedAssignment, UUID> {
    boolean existsByBedId(UUID bedId);
    long countByBedId(UUID bedId);

    Optional<BedAssignment> findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(UUID admissionId, String status);

    List<BedAssignment> findByAdmissionIdOrderByAssignedAtAscIdAsc(UUID admissionId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select a from BedAssignment a
            where a.admissionId = :admissionId and a.status = :status
            order by a.assignedAt desc
            """)
    Optional<BedAssignment> findActiveForUpdate(
            @Param("admissionId") UUID admissionId, @Param("status") String status);

    Optional<BedAssignment> findFirstByBedIdAndStatusOrderByAssignedAtDesc(UUID bedId, String status);

    boolean existsByBedIdAndStatus(UUID bedId, String status);
    long countByBedIdAndStatus(UUID bedId, String status);

    @Query("""
            select count(a) from BedAssignment a
            where a.status = :status
              and a.bedId in (select b.id from Bed b where b.roomId = :roomId and b.deletedAt is null)
            """)
    long countByRoomIdAndStatus(@Param("roomId") UUID roomId, @Param("status") String status);

    @Query("""
            select count(a) from BedAssignment a
            where a.status = :status
              and a.bedId in (select b.id from Bed b where b.wardId = :wardId and b.deletedAt is null)
            """)
    long countByWardIdAndStatus(@Param("wardId") UUID wardId, @Param("status") String status);

    List<BedAssignment> findByAdmissionIdOrderByAssignedAtDesc(UUID admissionId);
}
