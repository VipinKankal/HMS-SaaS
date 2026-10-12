package com.hms.patientbilling;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PatientRefundResponse(
        UUID id,
        UUID patientPaymentId,
        UUID refundMethodId,
        BigDecimal amount,
        String reason,
        String status,
        UUID requestedBy,
        UUID approvedBy,
        Instant processedAt,
        Instant createdAt,
        Instant updatedAt
) { }