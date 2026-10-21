package com.hms.modules.saasbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SaasTaxRecordResponse(
        UUID id,
        UUID saasInvoiceId,
        UUID saasInvoiceItemId,
        String taxName,
        String taxCode,
        BigDecimal rate,
        BigDecimal taxableAmount,
        BigDecimal taxAmount,
        Instant createdAt
) { }
