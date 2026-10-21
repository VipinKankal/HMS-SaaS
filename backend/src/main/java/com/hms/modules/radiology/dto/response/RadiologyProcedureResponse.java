package com.hms.modules.radiology.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record RadiologyProcedureResponse(
        UUID id,
        UUID organizationId,
        UUID categoryId,
        String name,
        String code,
        BigDecimal price,
        Integer durationMinutes,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }