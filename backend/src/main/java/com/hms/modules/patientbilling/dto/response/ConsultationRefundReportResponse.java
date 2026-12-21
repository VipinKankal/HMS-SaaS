package com.hms.modules.patientbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record ConsultationRefundReportResponse(
        UUID refundId,
        String status,
        BigDecimal refundAmount,
        String currencyCode,
        String reason,
        UUID branchId,
        String branchName,
        String patientName,
        String patientUhid,
        String appointmentNumber,
        Instant appointmentAt,
        UUID paymentId,
        BigDecimal paymentAmount,
        String paymentMethod,
        String paymentReference,
        Instant paidAt,
        String originalReceiptNumber,
        String refundMethod,
        Instant requestedAt,
        String requestedBy,
        Instant approvedAt,
        String approvedBy,
        Instant processedAt,
        String processedBy,
        String executionMethod,
        BigDecimal executedAmount,
        String executionReference,
        String executionNotes,
        String refundReceiptNumber,
        UUID processedByEmployeeId,
        String processedByRole
) {
}
