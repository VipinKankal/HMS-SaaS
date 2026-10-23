package com.hms.modules.patientbilling.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PatientDiscountResponse(
        UUID id,
        UUID patientBillId,
        String discountType,
        String description,
        BigDecimal percentage,
        BigDecimal amount,
        UUID approvedBy,
        Instant createdAt,
        Instant updatedAt
) { }