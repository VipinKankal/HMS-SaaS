package com.hms.staff.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.hms.audit.dto.response.AuditLogResponse;
import com.hms.audit.entity.AuditLog;
import com.hms.audit.repository.AuditLogRepository;
import com.hms.common.pagination.PageRequests;
import com.hms.common.pagination.PropertyPaths;
import com.hms.common.response.PageResponse;
import com.hms.common.security.AuthorizationService;

/**
 * Branch-scoped staff audit history. Only staff-management audit modules are exposed, and records
 * are filtered to the caller's branch scope so a hospital administrator cannot read audit events
 * from a branch they do not administer.
 */
@Service
public class StaffAuditHistoryService {

    private static final Set<String> STAFF_MODULES = Set.of(
            "STAFF", "STAFF_ROLE", "STAFF_CHECKLIST", "STAFF_DOCUMENT", "STAFF_SHIFT", "STAFF_INVITATION");

    private final AuditLogRepository auditLogRepository;
    private final StaffScopeService scope;
    private final AuthorizationService authorizationService;

    public StaffAuditHistoryService(AuditLogRepository auditLogRepository,
                                    StaffScopeService scope,
                                    AuthorizationService authorizationService) {
        this.auditLogRepository = auditLogRepository;
        this.scope = scope;
        this.authorizationService = authorizationService;
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> history(int page, int size) {
        authorizationService.requirePermission("STAFF_AUDIT_VIEW");
        UUID organizationId = scope.organizationId();
        Set<UUID> branches = scope.scopedBranchIds();
        var pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC,
                PropertyPaths.path(AuditLog::getCreatedAt)));
        Page<AuditLog> source = auditLogRepository.findByOrganizationIdAndModuleIn(
                organizationId, STAFF_MODULES, pageable);
        List<AuditLogResponse> content = source.getContent().stream()
                .filter(log -> log.getBranchId() == null || branches.contains(log.getBranchId()))
                .map(AuditLogResponse::from)
                .toList();
        return PageResponse.of(content, source.getNumber(), source.getSize(),
                source.getTotalElements(), source.getTotalPages());
    }

    /** Convenience overload for a bounded recent window (used by tests and internal callers). */
    @Transactional(readOnly = true)
    public List<AuditLogResponse> recent(int limit) {
        var pageable = PageRequest.of(0, Math.max(1, Math.min(limit, 100)),
                Sort.by(Sort.Direction.DESC, PropertyPaths.path(AuditLog::getCreatedAt)));
        return auditLogRepository.findByOrganizationIdAndModuleIn(scope.organizationId(), STAFF_MODULES, pageable)
                .map(AuditLogResponse::from).getContent();
    }
}
