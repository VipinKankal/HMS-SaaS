package com.hms.modules.ipd.dto.response;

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
        Instant updatedAt,
        String building,
        Integer floor,
        String genderPolicy,
        String description,
        String internalNotes,
        UUID createdBy,
        long version
) { }
