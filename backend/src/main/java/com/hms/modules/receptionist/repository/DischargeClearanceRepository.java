package com.hms.modules.receptionist.repository;

import com.hms.modules.receptionist.entity.DischargeClearance;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DischargeClearanceRepository extends JpaRepository<DischargeClearance, UUID> {

    List<DischargeClearance> findByAdmissionId(UUID admissionId);

    Optional<DischargeClearance> findByAdmissionIdAndClearanceType(UUID admissionId, String clearanceType);

    List<DischargeClearance> findByOrganizationIdAndBranchId(UUID organizationId, UUID branchId);
}
