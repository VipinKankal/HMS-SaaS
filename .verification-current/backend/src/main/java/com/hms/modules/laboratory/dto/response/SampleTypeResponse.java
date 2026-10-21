package com.hms.modules.laboratory.dto.response;

import java.time.Instant;
import java.util.UUID;

public record SampleTypeResponse(
        UUID id,
        UUID organizationId,
        String name,
        String code,
        String containerType,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }