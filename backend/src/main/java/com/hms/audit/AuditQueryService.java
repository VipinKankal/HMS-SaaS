package com.hms.audit;

import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.common.security.AuthorizationService;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuditQueryService {
    private final AuditLogRepository repository;
    private final AuthorizationService authorization;
    public AuditQueryService(AuditLogRepository repository, AuthorizationService authorization) {
        this.repository = repository;
        this.authorization = authorization;
    }

    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> list(int page, int size) {
        authorization.requirePermission("AUDIT_VIEW");
        return PageResponse.from(repository.findByOrganizationIdAndBranchId(
                authorization.requireOrganizationId(), authorization.requireBranchId(),
                PageRequests.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt", "id"))), AuditLogResponse::from);
    }
}
