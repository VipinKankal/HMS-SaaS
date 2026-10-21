package com.hms.modules.report.security;

/**
 * Permissions guarding reporting and export operations (§14, §15, §42).
 */
public final class ReportPermissions {

    public static final String VIEW = "REPORT_VIEW";
    public static final String EXPORT = "REPORT_EXPORT";
    public static final String DOWNLOAD = "REPORT_DOWNLOAD";

    private ReportPermissions() {
    }
}
