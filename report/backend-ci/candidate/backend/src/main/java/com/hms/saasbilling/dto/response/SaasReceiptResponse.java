package com.hms.modules.saasbilling.dto.response;

import java.time.Instant;
import java.util.UUID;

public record SaasReceiptResponse(
        UUID id,
        UUID saasPaymentId,
        String receiptNumber,
        UUID documentId,
        Instant issuedAt,
        Instant createdAt
) { }
