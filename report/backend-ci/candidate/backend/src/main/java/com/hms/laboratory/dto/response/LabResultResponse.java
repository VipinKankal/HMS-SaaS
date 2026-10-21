package com.hms.modules.laboratory.dto.response;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record LabResultResponse(
        UUID id,
        UUID labOrderItemId,
        String status,
        String resultSummary,
        UUID enteredBy,
        Instant enteredAt,
        UUID verifiedBy,
        Instant verifiedAt,
        UUID finalizedBy,
        Instant finalizedAt,
        Instant amendedAt,
        List<LabResultValueResponse> values,
        Instant createdAt,
        Instant updatedAt
) { }