package com.hms.modules.laboratory.dto.response;

import java.time.Instant;
import java.util.UUID;

public record SampleTypeResponse(
        UUID id,
        UUID organizationId,
        String name,
        String code,
        String containerType,
        String description,
        String status,
        Instant createdAt,
        Instant updatedAt
) {
    public SampleTypeResponse(UUID id, UUID organizationId, String name, String code, String containerType,
                              String status, Instant createdAt, Instant updatedAt) {
        this(id, organizationId, name, code, containerType, null, status, createdAt, updatedAt);
    }
}