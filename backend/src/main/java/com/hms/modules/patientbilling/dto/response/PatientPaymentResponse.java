package com.hms.modules.patientbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PatientPaymentResponse(
        UUID id,
        UUID patientBillId,
        UUID patientId,
        UUID paymentMethodId,
        BigDecimal amount,
        String currencyCode,
        String status,
        Instant paidAt,
        String referenceNumber,
        Instant createdAt,
        Instant updatedAt,
        UUID collectedBy,
        String collectedByName,
        String collectedByRole,
        Instant collectedAt,
        UUID organizationId,
        UUID branchId
) {
    public PatientPaymentResponse(
            UUID id,
            UUID patientBillId,
            UUID patientId,
            UUID paymentMethodId,
            BigDecimal amount,
            String currencyCode,
            String status,
            Instant paidAt,
            String referenceNumber,
            Instant createdAt,
            Instant updatedAt) {
        this(id, patientBillId, patientId, paymentMethodId, amount, currencyCode, status, paidAt,
                referenceNumber, createdAt, updatedAt, null, null, null, null, null, null);
    }
}