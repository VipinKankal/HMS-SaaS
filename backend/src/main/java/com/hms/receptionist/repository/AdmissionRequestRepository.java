package com.hms.receptionist.repository;

import com.hms.receptionist.entity.AdmissionRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface AdmissionRequestRepository extends JpaRepository<AdmissionRequest, UUID> {

    Page<AdmissionRequest> findByOrganizationIdAndBranchId(UUID organizationId, UUID branchId, Pageable pageable);

    Page<AdmissionRequest> findByOrganizationIdAndBranchIdAndStatus(UUID organizationId, UUID branchId, String status, Pageable pageable);

    Optional<AdmissionRequest> findByIdAndOrganizationId(UUID id, UUID organizationId);

    boolean existsByPatientIdAndStatusIn(UUID patientId, java.util.List<String> statuses);
}
