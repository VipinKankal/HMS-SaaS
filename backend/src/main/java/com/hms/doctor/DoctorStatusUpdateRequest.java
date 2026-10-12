package com.hms.doctor;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record DoctorStatusUpdateRequest(
        String status
) {
}
