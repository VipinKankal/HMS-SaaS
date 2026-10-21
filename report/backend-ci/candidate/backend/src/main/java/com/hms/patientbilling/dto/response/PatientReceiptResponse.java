package com.hms.modules.patientbilling.dto.response;

import java.time.Instant;
import java.util.UUID;

public record PatientReceiptResponse(
        UUID id,
        UUID patientPaymentId,
        String receiptNumber,
        UUID documentId,
        Instant issuedAt,
        Instant createdAt
) { }