package com.hms.appointment;

import jakarta.validation.constraints.Size;

public record AppointmentStatusUpdateRequest(
        @Size(max = 40) String status
) {
}
