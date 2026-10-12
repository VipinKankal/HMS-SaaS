package com.hms.appointment;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record AppointmentTypeStatusUpdateRequest(
        String status
) {
}
