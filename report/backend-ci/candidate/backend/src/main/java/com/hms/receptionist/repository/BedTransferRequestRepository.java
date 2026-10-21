package com.hms.modules.receptionist.repository;

import com.hms.modules.receptionist.entity.BedTransferRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface BedTransferRequestRepository extends JpaRepository<BedTransferRequest, UUID> {

    Page<BedTransferRequest> findByOrganizationIdAndBranchId(UUID organizationId, UUID branchId, Pageable pageable);

    Page<BedTransferRequest> findByOrganizationIdAndBranchIdAndStatus(UUID organizationId, UUID branchId, String status, Pageable pageable);

    Optional<BedTransferRequest> findByIdAndOrganizationId(UUID id, UUID organizationId);
}
