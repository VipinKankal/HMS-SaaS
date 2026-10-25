package com.hms.modules.ipd.repository;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.hms.modules.ipd.entity.BedAssignment;
public interface BedAssignmentRepository extends JpaRepository<BedAssignment, UUID> {
    boolean existsByBedId(UUID bedId);

    Optional<BedAssignment> findFirstByAdmissionIdAndStatusOrderByAssignedAtDesc(UUID admissionId, String status);

    Optional<BedAssignment> findFirstByBedIdAndStatusOrderByAssignedAtDesc(UUID bedId, String status);

    boolean existsByBedIdAndStatus(UUID bedId, String status);

    List<BedAssignment> findByAdmissionIdOrderByAssignedAtDesc(UUID admissionId);
}
