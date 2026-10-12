package com.hms.audit;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.UUID;

public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
    org.springframework.data.domain.Page<AuditLog> findByOrganizationIdAndBranchId(
            UUID organizationId, UUID branchId, org.springframework.data.domain.Pageable pageable);
}
