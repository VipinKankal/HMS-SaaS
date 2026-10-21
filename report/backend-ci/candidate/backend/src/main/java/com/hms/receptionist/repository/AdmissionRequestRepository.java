package com.hms.modules.receptionist.repository;

import com.hms.modules.receptionist.entity.AdmissionRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface AdmissionRequestRepository extends JpaRepository<AdmissionRequest, UUID> {

    Page<AdmissionRequest> findByOrganizationIdAndBranchId(UUID organizationId, UUID branchId, Pageable pageable);

    Page<AdmissionRequest> findByOrganizationIdAndBranchIdAndStatus(UUID organizationId, UUID branchId, String status, Pageable pageable);

    Optional<AdmissionRequest> findByIdAndOrganizationId(UUID id, UUID organizationId);

    boolean existsByPatientIdAndStatusIn(UUID patientId, java.util.List<String> statuses);
}
