package com.hms.modules.patientbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PatientPaymentTransactionResponse(
        UUID id,
        UUID patientPaymentId,
        String gatewayName,
        String transactionReference,
        String gatewayRequestId,
        String gatewayResponseCode,
        BigDecimal amount,
        String status,
        Instant initiatedAt,
        Instant completedAt,
        String failureReason,
        Instant createdAt,
        Instant updatedAt
) { }