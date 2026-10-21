package com.hms.modules.appointment.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record AppointmentTypeRequest(
        UUID branchId,
        @NotBlank @Size(max = 100) String name,
        @Size(max = 50) String code,
        @NotNull @Positive Integer durationMinutes,
        BigDecimal defaultFee,
        @Size(max = 30) String status
) {
}
