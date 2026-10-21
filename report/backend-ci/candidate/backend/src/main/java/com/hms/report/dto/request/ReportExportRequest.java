package com.hms.modules.report.dto.request;

import jakarta.validation.constraints.Size;

import java.util.Map;

/**
 * Request to render an asynchronous export of an authorized report (§42, §56). Filters are
 * optional and can never change tenant scope.
 */
public record ReportExportRequest(
        @Size(max = 20, message = "At most 20 filters are allowed")
        Map<String, String> filters
) {
}
