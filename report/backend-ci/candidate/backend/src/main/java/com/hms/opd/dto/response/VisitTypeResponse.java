package com.hms.modules.opd.dto.response;

import java.time.Instant;
import java.util.UUID;

public record VisitTypeResponse(
        UUID id,
        UUID organizationId,
        String code,
        String name,
        String description,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }