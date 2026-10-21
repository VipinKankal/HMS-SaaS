package com.hms.modules.saasbilling;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SaasDiscountResponse(
        UUID id,
        UUID saasInvoiceId,
        String discountType,
        String description,
        BigDecimal percentage,
        BigDecimal amount,
        Instant createdAt,
        Instant updatedAt
) { }
