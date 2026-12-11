package com.hms.modules.appointment.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AppointmentPaymentHistoryResponse(
        UUID paymentId,
        UUID collectionId,
        String receiptNumber,
        Instant paidAt,
        BigDecimal amount,
        String paymentMethod,
        String transactionReference,
        String status,
        String collectedBy,
        BigDecimal remainingRefundableAmount,
        List<AppointmentPaymentRefundResponse> refunds) {
}
