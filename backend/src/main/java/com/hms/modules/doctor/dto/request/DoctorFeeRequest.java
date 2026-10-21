package com.hms.modules.doctor.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record DoctorFeeRequest(
        @NotNull UUID branchId,
        UUID appointmentTypeId,
        @NotNull @PositiveOrZero BigDecimal fee,
        @Size(min = 3, max = 3) String currencyCode,
        @NotNull Instant effectiveFrom,
        Instant effectiveTo,
        @Size(max = 30) String status
) {
}
