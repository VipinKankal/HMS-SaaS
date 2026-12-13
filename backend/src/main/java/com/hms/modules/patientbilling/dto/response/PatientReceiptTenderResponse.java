package com.hms.modules.patientbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PatientReceiptTenderResponse(
        UUID paymentId,
        String receiptNumber,
        Instant paidAt,
        BigDecimal amount,
        String paymentMethod,
        String transactionReference,
        String status,
        BigDecimal remainingBalance) {
}
