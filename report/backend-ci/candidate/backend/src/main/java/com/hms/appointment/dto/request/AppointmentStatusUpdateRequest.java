package com.hms.modules.appointment.dto.request;

import jakarta.validation.constraints.Size;

public record AppointmentStatusUpdateRequest(
        @Size(max = 40) String status
) {
}
