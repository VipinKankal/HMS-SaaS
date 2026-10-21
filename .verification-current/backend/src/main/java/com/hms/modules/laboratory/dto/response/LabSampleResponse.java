package com.hms.modules.laboratory.dto.response;

import java.time.Instant;
import java.util.UUID;

public record LabSampleResponse(
        UUID id,
        UUID labOrderId,
        UUID sampleTypeId,
        String barcode,
        String status,
        Instant collectedAt,
        UUID collectedBy,
        Instant receivedAt,
        Instant rejectedAt,
        String rejectedReason,
        Instant createdAt,
        Instant updatedAt
) { }