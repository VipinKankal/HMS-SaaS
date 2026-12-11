package com.hms.modules.appointment.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AppointmentPaymentRefundResponse(
        UUID refundId,
        String receiptNumber,
        Instant requestedAt,
        Instant processedAt,
        BigDecimal amount,
        String refundMethod,
        String status,
        String reason,
        String requestedBy,
        String approvedBy,
        String processedBy) {
}
