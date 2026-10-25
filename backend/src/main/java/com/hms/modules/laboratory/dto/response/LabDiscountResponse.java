package com.hms.modules.laboratory.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record LabDiscountResponse(
        UUID id,
        UUID organizationId,
        String name,
        String kind,
        BigDecimal value,
        String eligibleType,
        UUID eligibleId,
        UUID branchId,
        Instant effectiveFrom,
        Instant effectiveUntil,
        String reason,
        String status,
        UUID createdBy,
        Instant createdAt
) { }

