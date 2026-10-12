package com.hms.report;

import java.util.List;

/**
 * An authorized, paginated report definition (§42). Each definition declares the permission a
 * caller must hold and the columns it exposes; the data source is always tenant-scoped.
 */
public record ReportDefinition(
        String code,
        String title,
        String module,
        String permission,
        List<ReportColumn> columns,
        ReportDataProvider provider
) {
    public ReportDefinition {
        columns = List.copyOf(columns);
    }
}
