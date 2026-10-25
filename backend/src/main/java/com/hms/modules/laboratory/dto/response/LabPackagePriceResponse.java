package com.hms.modules.laboratory.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record LabPackagePriceResponse(
        UUID id,
        UUID packageId,
        Integer compositionVersion,
        UUID branchId,
        BigDecimal packagePrice,
        BigDecimal mrp,
        BigDecimal hospitalSellingPrice,
        Instant effectiveFrom,
        String reason,
        String status,
        Integer versionNumber,
        UUID createdBy,
        Instant createdAt
) { }
