package com.hms.modules.radiology.dto.response;

import java.time.Instant;
import java.util.UUID;

public record RadiologyReportResponse(
        UUID id,
        UUID radiologyStudyId,
        UUID radiologistId,
        String reportNumber,
        String findings,
        String impression,
        String status,
        Instant preliminaryAt,
        Instant finalizedAt,
        Instant amendedAt,
        UUID documentId,
        Instant createdAt,
        Instant updatedAt
) { }