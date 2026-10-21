package com.hms.modules.staff.dto.response;

import java.time.Instant;
import java.util.UUID;

/** Configurable shift definition view. */
public record ShiftDefinitionResponse(
        UUID id,
        UUID branchId,
        String code,
        String name,
        String startTime,
        String endTime,
        boolean crossesMidnight,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }
