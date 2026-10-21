package com.hms.modules.radiology.dto.response;

import java.time.Instant;
import java.util.UUID;

public record RadiologyStudyResponse(
        UUID id,
        UUID radiologyOrderId,
        UUID modalityId,
        String studyInstanceUid,
        String seriesInstanceUid,
        String sopInstanceUid,
        String accessionNumber,
        Instant performedAt,
        String status,
        UUID technicianUserId,
        Instant completedAt,
        Instant createdAt,
        Instant updatedAt
) { }