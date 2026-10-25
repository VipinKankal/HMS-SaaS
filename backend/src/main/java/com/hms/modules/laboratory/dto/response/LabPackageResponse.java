package com.hms.modules.laboratory.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record LabPackageResponse(
        UUID id,
        UUID organizationId,
        String code,
        String name,
        String description,
        String catalogStatus,
        Integer currentCompositionVersion,
        UUID createdBy,
        Instant createdAt,
        UUID updatedBy,
        Instant updatedAt
) { }

