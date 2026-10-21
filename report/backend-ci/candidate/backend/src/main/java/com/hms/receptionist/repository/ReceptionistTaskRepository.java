package com.hms.modules.receptionist.repository;

import com.hms.modules.receptionist.entity.ReceptionistTask;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ReceptionistTaskRepository extends JpaRepository<ReceptionistTask, UUID> {

    Page<ReceptionistTask> findByOrganizationIdAndBranchId(UUID organizationId, UUID branchId, Pageable pageable);

    Page<ReceptionistTask> findByOrganizationIdAndBranchIdAndStatus(UUID organizationId, UUID branchId, String status, Pageable pageable);

    Page<ReceptionistTask> findByOrganizationIdAndBranchIdAndAssignedTo(UUID organizationId, UUID branchId, UUID assignedTo, Pageable pageable);

    Optional<ReceptionistTask> findByIdAndOrganizationId(UUID id, UUID organizationId);
}
