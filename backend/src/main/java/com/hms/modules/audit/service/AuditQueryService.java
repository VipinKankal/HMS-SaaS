package com.hms.modules.audit.service;

import org.springframework.data.domain.Sort;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;
import java.time.Instant;

import com.hms.modules.audit.dto.response.AuditLogResponse;
import com.hms.modules.audit.repository.AuditLogRepository;
import com.hms.modules.breakglass.service.BreakGlassService;
import com.hms.modules.breakglass.BreakGlassScope;
import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
@Service
public class AuditQueryService {
    private final AuditLogRepository repository;
    private final AuthorizationService authorization;
    private final BreakGlassService breakGlassService;
    public AuditQueryService(AuditLogRepository repository, AuthorizationService authorization, BreakGlassService breakGlassService) {
        this.repository = repository;
        this.authorization = authorization;
        this.breakGlassService = breakGlassService;
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> list(int page, int size) {
        return list(page, size, null, null, null, null, null, null);
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> list(int page, int size, UUID branchFilter,
            UUID actorId, String action, Instant from, Instant to, String requestId) {
        authorization.requirePermission("AUDIT_VIEW");
        UUID organizationId = authorization.requireOrganizationId();
        UUID branchId = authorization.currentUser().branch().orElse(null);
        if (branchId != null) {
            try {
                breakGlassService.enforceBreakGlassAccess(BreakGlassScope.AUDIT_READ);
                branchId = null; // break-glass grants org-wide access
            } catch (com.hms.common.exception.AuthorizationException ignored) {
                // no active grant, use branch-scoped query
            }
        }
        if (branchFilter != null) {
            if (branchId != null && !branchId.equals(branchFilter)) {
                return PageResponse.of(java.util.List.of(), 0, PageRequests.normalizeSize(size), 0, 0);
            }
            branchId = branchFilter;
        }
        var pageable = PageRequests.of(page, size, Sort.by(
                Sort.Order.desc("createdAt"),
                Sort.Order.desc("id")));
        if (branchFilter == null && actorId == null && action == null
                && from == null && to == null && requestId == null) {
            return PageResponse.from(repository.findByOrganizationIdAndBranchId(
                    organizationId, branchId, pageable), AuditLogResponse::from);
        }
        return PageResponse.from(repository.searchUnifiedScoped(organizationId,
                branchId, from, to, action, actorId, requestId,
                pageable), AuditLogResponse::from);
    }
}
