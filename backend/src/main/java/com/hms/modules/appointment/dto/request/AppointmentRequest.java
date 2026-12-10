package com.hms.modules.appointment.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.UUID;

public record AppointmentRequest(
        @NotNull UUID patientId,
        @NotNull UUID doctorId,
        @NotNull UUID departmentId,
        @NotNull UUID appointmentTypeId,
        @NotNull Instant scheduledStartAt,
        Instant scheduledEndAt,
        @Size(max = 500) String reason,
        String notes,
        String consultationMode
) {
}
