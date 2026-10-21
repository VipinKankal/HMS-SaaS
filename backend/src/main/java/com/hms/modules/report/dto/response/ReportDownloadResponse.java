package com.hms.modules.report.dto.response;

import java.time.Instant;

/**
 * Short-lived, signed download grant for a completed export (§58).
 */
public record ReportDownloadResponse(
        String fileName,
        String mimeType,
        Long fileSize,
        String downloadUrl,
        Instant expiresAt
) {
}
