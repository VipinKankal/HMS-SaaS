package com.hms.ipd;

import java.time.Instant;
import java.util.UUID;

public record WardResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        String name,
        String code,
        String wardType,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }
