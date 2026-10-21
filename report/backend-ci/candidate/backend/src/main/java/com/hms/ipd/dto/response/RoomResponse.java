package com.hms.modules.ipd.dto.response;

import java.time.Instant;
import java.util.UUID;

public record RoomResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID wardId,
        String roomNumber,
        String roomType,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }
