package com.hms.radiology;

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