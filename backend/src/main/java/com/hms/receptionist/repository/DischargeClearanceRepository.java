package com.hms.receptionist.repository;

import com.hms.receptionist.entity.DischargeClearance;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface DischargeClearanceRepository extends JpaRepository<DischargeClearance, UUID> {

    List<DischargeClearance> findByAdmissionId(UUID admissionId);

    Optional<DischargeClearance> findByAdmissionIdAndClearanceType(UUID admissionId, String clearanceType);

    List<DischargeClearance> findByOrganizationIdAndBranchId(UUID organizationId, UUID branchId);
}
