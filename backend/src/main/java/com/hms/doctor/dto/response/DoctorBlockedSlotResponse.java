package com.hms.doctor.dto.response;

import java.time.Instant;
import java.util.UUID;

public record DoctorBlockedSlotResponse(
        UUID id,
        UUID doctorId,
        UUID branchId,
        Instant startAt,
        Instant endAt,
        String reason,
        String status,
        Instant createdAt,
        Instant updatedAt
) {
}
