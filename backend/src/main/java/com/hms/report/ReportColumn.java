package com.hms.report;

/**
 * A single column of a report definition, in stable display/export order.
 */
public record ReportColumn(String key, String header) {
}
