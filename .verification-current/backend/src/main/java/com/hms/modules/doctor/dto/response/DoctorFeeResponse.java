package com.hms.modules.doctor.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record DoctorFeeResponse(
        UUID id,
        UUID doctorId,
        UUID branchId,
        UUID appointmentTypeId,
        BigDecimal fee,
        String currencyCode,
        Instant effectiveFrom,
        Instant effectiveTo,
        String status,
        Instant createdAt,
        Instant updatedAt
) {
}
