package com.hms.modules.audit.service;

import com.hms.common.pagination.PropertyPaths;
import org.springframework.data.domain.Sort;

import com.hms.modules.audit.entity.AuditLog;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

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
        return PageResponse.from(repository.findByOrganizationIdAndBranchId(
                organizationId, branchId,
                PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, PropertyPaths.path(AuditLog::getCreatedAt)).and(Sort.by(Sort.Direction.DESC, PropertyPaths.path(AuditLog::getId))))), AuditLogResponse::from);
    }
}
