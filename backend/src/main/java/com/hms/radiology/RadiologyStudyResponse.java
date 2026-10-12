package com.hms.radiology;

import java.time.Instant;
import java.util.UUID;

public record RadiologyStudyResponse(
        UUID id,
        UUID radiologyOrderId,
        UUID modalityId,
        Instant performedAt,
        String status,
        UUID technicianUserId,
        Instant completedAt,
        Instant createdAt,
        Instant updatedAt
) { }