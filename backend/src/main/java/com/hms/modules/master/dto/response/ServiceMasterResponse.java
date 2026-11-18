package com.hms.modules.master.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ServiceMasterResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID departmentId,
        String code,
        String name,
        String description,
        String serviceType,
        String serviceCategory,
        BigDecimal defaultPrice,
        Boolean taxApplicable,
        String taxCode,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }
