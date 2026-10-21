package com.hms.modules.saasbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SaasRefundResponse(
        UUID id,
        UUID saasPaymentId,
        BigDecimal amount,
        String reason,
        String status,
        UUID requestedBy,
        UUID approvedBy,
        Instant processedAt,
        Instant createdAt,
        Instant updatedAt
) { }
