package com.hms.radiology;

import java.time.Instant;
import java.util.UUID;

public record RadiologyModalityResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID modalityTypeId,
        String name,
        String code,
        String aeTitle,
        String location,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }