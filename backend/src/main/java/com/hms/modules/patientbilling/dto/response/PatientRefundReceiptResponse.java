package com.hms.modules.patientbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PatientRefundReceiptResponse(
        UUID refundId,
        String hospitalName,
        String hospitalLegalName,
        String hospitalRegistrationNumber,
        String hospitalPhone,
        String hospitalEmail,
        String hospitalAddress,
        String branchName,
        String branchPhone,
        String branchAddress,
        String refundReceiptNumber,
        String originalReceiptNumber,
        String patientName,
        String patientUhid,
        String appointmentNumber,
        Instant appointmentDateTime,
        Instant refundDateTime,
        String originalPaymentMethod,
        String originalTransactionReference,
        BigDecimal refundAmount,
        String currencyCode,
        String refundReason,
        String refundStatus,
        String approvedBy,
        String processedBy) {
}
