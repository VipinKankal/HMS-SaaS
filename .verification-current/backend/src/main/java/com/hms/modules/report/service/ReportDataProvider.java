package com.hms.modules.report.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.Map;
import java.util.UUID;

/**
 * Tenant-scoped, paginated data source behind a report (§42, §56). Implementations must apply the
 * server-derived organization/branch scope themselves; filters never override tenant scope.
 */
public interface ReportDataProvider {

    Page<Map<String, Object>> search(UUID organizationId,
                                     UUID branchId,
                                     Map<String, String> filters,
                                     Pageable pageable);
}
