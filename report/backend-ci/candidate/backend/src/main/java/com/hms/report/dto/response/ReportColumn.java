package com.hms.modules.report.dto.response;

/**
 * A single column of a report definition, in stable display/export order.
 */
public record ReportColumn(String key, String header) {
}
