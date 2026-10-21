package com.hms.modules.report.dto.response;

import java.time.Instant;
import java.util.UUID;

/**
 * Status of a durable report-export job (§42, §56).
 */
public record ReportExportResponse(
        UUID id,
        String reportCode,
        String status,
        Integer rowCount,
        String fileName,
        String mimeType,
        Long fileSize,
        String errorMessage,
        Instant createdAt,
        Instant updatedAt,
        Instant completedAt
) {
}
