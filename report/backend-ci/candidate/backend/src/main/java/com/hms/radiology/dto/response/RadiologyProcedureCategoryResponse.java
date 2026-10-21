package com.hms.modules.radiology.dto.response;

import java.time.Instant;
import java.util.UUID;

public record RadiologyProcedureCategoryResponse(
        UUID id,
        UUID organizationId,
        String name,
        String code,
        String description,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }