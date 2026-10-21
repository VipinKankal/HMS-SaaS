package com.hms.modules.saasbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SaasInvoiceItemResponse(
        UUID id,
        UUID saasInvoiceId,
        UUID planId,
        String description,
        BigDecimal quantity,
        BigDecimal unitPrice,
        BigDecimal priceSnapshot,
        BigDecimal amount,
        Instant createdAt,
        Instant updatedAt
) { }
