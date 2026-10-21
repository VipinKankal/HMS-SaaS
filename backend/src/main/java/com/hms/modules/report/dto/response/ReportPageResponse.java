package com.hms.modules.report.dto.response;

import java.util.List;
import java.util.Map;

import com.hms.common.response.PageResponse;
/**
 * A page of an authorized report, with its column metadata for stable rendering/export (§42).
 */
public record ReportPageResponse(
        String code,
        String title,
        List<ReportColumn> columns,
        PageResponse<Map<String, Object>> rows
) {
    public ReportPageResponse {
        columns = List.copyOf(columns);
    }
}
