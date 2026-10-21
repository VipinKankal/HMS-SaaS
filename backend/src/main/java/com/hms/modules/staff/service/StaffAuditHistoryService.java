package com.hms.modules.staff.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.audit.dto.response.AuditLogResponse;
import com.hms.modules.audit.entity.AuditLog;
import com.hms.modules.audit.repository.AuditLogRepository;
import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.BusinessValidationException;
import com.hms.common.pagination.PageRequests;
import com.hms.common.pagination.PropertyPaths;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;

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
        return history(page, size, null, null, null, null, null);
    }

    /**
     * Paginated staff audit history with optional branch, date-range, module and action filters.
     * Every filter is validated against the caller's branch scope; a client-supplied branch id can
     * never widen visibility beyond the caller's assigned branches.
     */
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> history(int page, int size, UUID branchId,
                                                  LocalDate from, LocalDate to,
                                                  String module, String action) {
        authorizationService.requirePermission("STAFF_AUDIT_VIEW");
        UUID organizationId = scope.organizationId();
        Set<UUID> branches = scope.scopedBranchIds();
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessValidationException("AUDIT_DATE_RANGE_INVALID",
                    "The start date must be on or before the end date");
        }
        Set<String> modules = resolveModules(module);
        UUID effectiveBranchId = resolveEffectiveBranch(branchId, branches);
        Instant fromInstant = from == null ? null : from.atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant toInstant = to == null ? null : to.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
        String normalizedAction = action == null || action.isBlank() ? null : action.trim();

        var pageable = PageRequests.of(page, size, Sort.by(Sort.Direction.DESC,
                PropertyPaths.path(AuditLog::getCreatedAt)));
        Page<AuditLog> source = auditLogRepository.searchScoped(organizationId, modules, effectiveBranchId,
                fromInstant, toInstant, normalizedAction, pageable);
        List<AuditLogResponse> content = source.getContent().stream()
                .filter(log -> log.getBranchId() == null || branches.contains(log.getBranchId()))
                .map(auditLog -> AuditLogResponse.from(auditLog))
                .toList();
        return PageResponse.of(content, source.getNumber(), source.getSize(),
                source.getTotalElements(), source.getTotalPages());
    }

    /** Convenience overload for a bounded recent window (used by tests and internal callers). */
    @Transactional(readOnly = true)
    public List<AuditLogResponse> recent(int limit) {
        return recent(limit, null);
    }

    /** Most recent staff audit events, optionally narrowed to one branch in the caller's scope. */
    @Transactional(readOnly = true)
    public List<AuditLogResponse> recent(int limit, UUID branchId) {
        authorizationService.requirePermission("STAFF_AUDIT_VIEW");
        Set<UUID> branches = scope.scopedBranchIds();
        UUID effectiveBranchId = resolveEffectiveBranch(branchId, branches);
        var pageable = PageRequest.of(0, Math.max(1, Math.min(limit, 100)),
                Sort.by(Sort.Direction.DESC, PropertyPaths.path(AuditLog::getCreatedAt)));
        return auditLogRepository.searchScoped(scope.organizationId(), STAFF_MODULES, effectiveBranchId,
                        null, null, null, pageable)
                .getContent().stream()
                .filter(log -> log.getBranchId() == null || branches.contains(log.getBranchId()))
                .limit(Math.max(1, Math.min(limit, 100)))
                .map(auditLog -> AuditLogResponse.from(auditLog))
                .toList();
    }

    /** Restricts a requested branch to the caller's scope; a single-branch scope filters in SQL. */
    private UUID resolveEffectiveBranch(UUID branchId, Set<UUID> branches) {
        if (branchId != null) {
            if (!branches.contains(branchId)) {
                throw new AuthorizationException("BRANCH_ACCESS_DENIED", "Branch access denied");
            }
            return branchId;
        }
        return branches.size() == 1 ? branches.iterator().next() : null;
    }

    private static Set<String> resolveModules(String module) {
        if (module == null || module.isBlank()) {
            return STAFF_MODULES;
        }
        String normalized = module.trim().toUpperCase(java.util.Locale.ROOT);
        if (!STAFF_MODULES.contains(normalized)) {
            throw new BusinessValidationException("AUDIT_MODULE_FILTER_INVALID",
                    "Module filter must be one of the staff audit modules");
        }
        return Set.of(normalized);
    }
}
