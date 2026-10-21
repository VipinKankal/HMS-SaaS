package com.hms.modules.laboratory.dto.response;

import java.time.Instant;
import java.util.UUID;

public record LabResultValueResponse(
        UUID id,
        UUID labResultId,
        String parameterName,
        String resultValue,
        String unit,
        String referenceRange,
        String flag,
        Instant createdAt,
        Instant updatedAt
) { }