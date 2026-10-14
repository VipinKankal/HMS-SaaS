package com.hms.ipd.dto.response;

import java.time.Instant;
import java.util.UUID;

public record BedResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID wardId,
        UUID roomId,
        String bedNumber,
        String bedType,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }
