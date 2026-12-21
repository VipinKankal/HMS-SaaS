package com.hms.modules.patientbilling.dto.response;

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
        Instant updatedAt,
        String executionMethod,
        BigDecimal executedAmount,
        String executionReference,
        String executionNotes,
        UUID processedBy,
        String processedByName,
        String processedByRole
) {
    public PatientRefundResponse(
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
            Instant updatedAt) {
        this(id, patientPaymentId, refundMethodId, amount, reason, status, requestedBy, approvedBy,
                processedAt, createdAt, updatedAt, null, null, null, null, null, null, null);
    }

    public PatientRefundResponse(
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
            Instant updatedAt,
            String executionMethod,
            BigDecimal executedAmount,
            String executionReference,
            String executionNotes,
            UUID processedBy,
            String processedByName) {
        this(id, patientPaymentId, refundMethodId, amount, reason, status, requestedBy, approvedBy,
                processedAt, createdAt, updatedAt, executionMethod, executedAmount,
                executionReference, executionNotes, processedBy, processedByName, null);
    }

    public PatientRefundResponse(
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
            Instant updatedAt,
            String executionMethod,
            BigDecimal executedAmount,
            String executionReference,
            String executionNotes,
            UUID processedBy) {
        this(id, patientPaymentId, refundMethodId, amount, reason, status, requestedBy, approvedBy,
                processedAt, createdAt, updatedAt, executionMethod, executedAmount,
                executionReference, executionNotes, processedBy, null, null);
    }
}