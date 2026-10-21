package com.hms.modules.saasbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SaasCouponUsageResponse(
        UUID id,
        UUID couponId,
        UUID organizationId,
        UUID branchId,
        UUID saasInvoiceId,
        BigDecimal discountAmount,
        Instant usedAt,
        Instant createdAt
) { }
