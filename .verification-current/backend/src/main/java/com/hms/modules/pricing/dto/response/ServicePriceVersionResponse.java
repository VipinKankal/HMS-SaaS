package com.hms.modules.pricing.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * One immutable price version row as exposed to the Hospital Owner.
 */
public record ServicePriceVersionResponse(
        UUID versionId,
        String serviceKind,
        UUID serviceId,
        String serviceName,
        String serviceCode,
        UUID branchId,
        String branchName,
        UUID appointmentTypeId,
        BigDecimal previousPrice,
        BigDecimal price,
        String currencyCode,
        String status,
        Instant effectiveFrom,
        Instant effectiveTo,
        String changeReason,
        UUID createdBy,
        Instant createdAt
) { }
