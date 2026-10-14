package com.hms.ipd.dto.response;

import java.time.Instant;
import java.util.UUID;

public record BedAssignmentResponse(
        UUID id,
        UUID admissionId,
        UUID bedId,
        Instant assignedAt,
        Instant releasedAt,
        String status,
        UUID assignedBy,
        String releaseReason,
        Instant createdAt,
        Instant updatedAt
) { }
