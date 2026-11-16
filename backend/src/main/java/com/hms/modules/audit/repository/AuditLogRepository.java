package com.hms.modules.audit.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.UUID;

import com.hms.modules.audit.entity.AuditLog;
public interface AuditLogRepository extends JpaRepository<AuditLog, UUID> {
    org.springframework.data.domain.Page<AuditLog> findByOrganizationIdAndBranchId(
            UUID organizationId, UUID branchId, org.springframework.data.domain.Pageable pageable);

    org.springframework.data.domain.Page<AuditLog> findByOrganizationId(
            UUID organizationId, org.springframework.data.domain.Pageable pageable);

    org.springframework.data.domain.Page<AuditLog> findByOrganizationIdAndModuleIn(
            UUID organizationId, Collection<String> modules, org.springframework.data.domain.Pageable pageable);

    @Query("select a from AuditLog a where a.organizationId = :organizationId "
            + "and a.module in :modules "
            + "and (cast(:branchId as uuid) is null or a.branchId is null or a.branchId = :branchId) "
            + "and (cast(:from as timestamp) is null or a.createdAt >= :from) "
            + "and (cast(:to as timestamp) is null or a.createdAt <= :to) "
            + "and (cast(:action as string) is null or a.action = :action)")
    org.springframework.data.domain.Page<AuditLog> searchScoped(
            @Param("organizationId") UUID organizationId,
            @Param("modules") Collection<String> modules,
            @Param("branchId") UUID branchId,
            @Param("from") Instant from,
            @Param("to") Instant to,
            @Param("action") String action,
            org.springframework.data.domain.Pageable pageable);

    @Query("select a from AuditLog a where a.organizationId = :organizationId "
            + "and (cast(:branchId as uuid) is null or a.branchId is null or a.branchId = :branchId) "
            + "and (cast(:from as timestamp) is null or a.createdAt >= :from) "
            + "and (cast(:to as timestamp) is null or a.createdAt <= :to) "
            + "and (cast(:action as string) is null or a.action = :action) "
            + "and (cast(:userId as uuid) is null or a.userId = :userId) "
            + "and (cast(:requestId as string) is null or a.requestId = :requestId)")
    org.springframework.data.domain.Page<AuditLog> searchUnifiedScoped(
            @Param("organizationId") UUID organizationId,
            @Param("branchId") UUID branchId,
            @Param("from") Instant from,
            @Param("to") Instant to,
            @Param("action") String action,
            @Param("userId") UUID userId,
            @Param("requestId") String requestId,
            org.springframework.data.domain.Pageable pageable);
}
