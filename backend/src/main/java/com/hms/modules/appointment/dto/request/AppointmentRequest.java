package com.hms.modules.appointment.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.math.BigDecimal;
import java.util.UUID;

public record AppointmentRequest(
        @NotNull UUID patientId,
        @NotNull UUID doctorId,
        @NotNull UUID departmentId,
        @NotNull UUID appointmentTypeId,
        Instant scheduledStartAt,
        Instant scheduledEndAt,
        @Size(max = 500) String reason,
        String notes,
        String consultationMode,
        String paymentChoice,
        UUID paymentMethodId,
        BigDecimal amountReceived,
        LocalDate appointmentDate,
        LocalTime appointmentTime
) {
    public AppointmentRequest(UUID patientId, UUID doctorId, UUID departmentId, UUID appointmentTypeId,
            Instant scheduledStartAt, Instant scheduledEndAt, String reason, String notes, String consultationMode,
            String paymentChoice, UUID paymentMethodId, BigDecimal amountReceived) {
        this(patientId, doctorId, departmentId, appointmentTypeId, scheduledStartAt, scheduledEndAt, reason, notes,
                consultationMode, paymentChoice, paymentMethodId, amountReceived, null, null);
    }
}
