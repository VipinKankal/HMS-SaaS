package com.hms.modules.radiology.dto.response;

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
        String description,
        String status,
        Instant createdAt,
        Instant updatedAt
) {
    public RadiologyModalityResponse(UUID id, UUID organizationId, UUID branchId, UUID modalityTypeId,
                                     String name, String code, String aeTitle, String location, String status,
                                     Instant createdAt, Instant updatedAt) {
        this(id, organizationId, branchId, modalityTypeId, name, code, aeTitle, location, null, status,
                createdAt, updatedAt);
    }
}