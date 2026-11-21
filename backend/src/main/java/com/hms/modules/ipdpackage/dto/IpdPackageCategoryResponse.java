package com.hms.modules.ipdpackage.dto;

import java.time.Instant;
import java.util.UUID;

public record IpdPackageCategoryResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        String code,
        String name,
        String description,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }
