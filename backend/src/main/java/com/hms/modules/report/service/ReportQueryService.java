package com.hms.modules.report.service;

import org.springframework.data.domain.Page;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.hms.common.pagination.PageRequests;
import com.hms.common.response.PageResponse;
import com.hms.security.AuthorizationService;
import com.hms.modules.report.dto.response.ReportDefinitionResponse;
import com.hms.modules.report.dto.response.ReportPageResponse;
import com.hms.modules.report.entity.ReportDefinition;
import com.hms.modules.report.mapper.ReportMapper;
import com.hms.modules.report.provider.ReportRegistry;
import com.hms.modules.report.security.ReportPermissions;
/**
 * Authorized, paginated report queries (§42). Every query is permission-guarded and scoped to the
 * caller's server-derived organization/branch; clients choose a report code and filters only.
 */
@Service
public class ReportQueryService {

    private final ReportRegistry registry;
    private final AuthorizationService authorizationService;

    public ReportQueryService(ReportRegistry registry, AuthorizationService authorizationService) {
        this.registry = registry;
        this.authorizationService = authorizationService;
    }

    @Transactional(readOnly = true)
    public List<ReportDefinitionResponse> listDefinitions() {
        authorizationService.requirePermission(ReportPermissions.VIEW);
        return registry.definitions().stream().map(ReportMapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public ReportPageResponse run(String reportCode, Map<String, String> filters, int page, int size) {
        authorizationService.requirePermission(ReportPermissions.VIEW);
        UUID organizationId = authorizationService.requireOrganizationId();
        UUID branchId = authorizationService.currentUser().branch().orElse(null);
        ReportDefinition definition = registry.require(reportCode);
        authorizationService.requirePermission(definition.permission());

        Page<Map<String, Object>> rows = definition.provider().search(
                organizationId, branchId, filters, PageRequests.of(page, size));
        return new ReportPageResponse(
                definition.code(),
                definition.title(),
                definition.columns(),
                PageResponse.from(rows, row -> row));
    }
}
