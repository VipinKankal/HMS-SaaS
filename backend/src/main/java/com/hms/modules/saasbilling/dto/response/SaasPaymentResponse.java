package com.hms.modules.saasbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SaasPaymentResponse(
        UUID id,
        UUID saasInvoiceId,
        UUID organizationId,
        BigDecimal amount,
        String currencyCode,
        String status,
        Instant paidAt,
        String referenceNumber,
        Instant createdAt,
        Instant updatedAt
) { }
