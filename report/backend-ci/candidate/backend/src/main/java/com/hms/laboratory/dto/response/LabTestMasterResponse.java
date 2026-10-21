package com.hms.modules.laboratory.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LabTestMasterResponse(
        UUID id,
        UUID organizationId,
        String name,
        String code,
        String description,
        UUID sampleTypeId,
        BigDecimal price,
        Integer turnaroundMinutes,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }