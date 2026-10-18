package com.hms.audit.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Collection;
import java.util.UUID;

import com.hms.audit.entity.AuditLog;
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
    org.springframework.data.domain.Page<AuditLog> findByOrganizationIdAndBranchId(
            UUID organizationId, UUID branchId, org.springframework.data.domain.Pageable pageable);

    org.springframework.data.domain.Page<AuditLog> findByOrganizationId(
            UUID organizationId, org.springframework.data.domain.Pageable pageable);

    org.springframework.data.domain.Page<AuditLog> findByOrganizationIdAndModuleIn(
            UUID organizationId, Collection<String> modules, org.springframework.data.domain.Pageable pageable);
}
