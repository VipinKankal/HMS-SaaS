package com.hms.modules.appointment.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AppointmentTypeResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        String name,
        String code,
        Integer durationMinutes,
        BigDecimal defaultFee,
        String status,
        Instant createdAt,
        Instant updatedAt
) {
}
