package com.hms.modules.doctor.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public record DoctorBlockedSlotRequest(
        @NotNull UUID branchId,
        @NotNull Instant startAt,
        @NotNull Instant endAt,
        @Size(max = 500) String reason,
        @Size(max = 30) String status
) {
}
