package com.hms.modules.patientbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PatientTaxRecordResponse(
        UUID id,
        UUID patientBillId,
        UUID patientBillItemId,
        String taxName,
        String taxCode,
        BigDecimal rate,
        BigDecimal taxableAmount,
        BigDecimal taxAmount,
        Instant createdAt
) { }