package com.hms.modules.saasbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SaasCouponResponse(
        UUID id,
        UUID companyId,
        String code,
        String name,
        String discountType,
        BigDecimal discountValue,
        BigDecimal maxDiscountAmount,
        Integer maxTotalUsages,
        Integer maxUsagesPerOrganization,
        Instant validFrom,
        Instant validTo,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }
