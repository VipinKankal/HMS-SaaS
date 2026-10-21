package com.hms.modules.master.dto.response;

import java.time.Instant;
import java.util.UUID;

public record DepartmentResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        String name,
        String code,
        String description,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }
