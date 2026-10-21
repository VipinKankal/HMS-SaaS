package com.hms.modules.report.dto.response;

import java.util.List;

/**
 * Report catalogue entry exposed to authorized clients (§42).
 */
public record ReportDefinitionResponse(
        String code,
        String title,
        String module,
        List<ReportColumn> columns
) {
    public ReportDefinitionResponse {
        columns = List.copyOf(columns);
    }
}
