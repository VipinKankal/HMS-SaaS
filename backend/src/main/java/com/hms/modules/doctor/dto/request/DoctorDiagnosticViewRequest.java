package com.hms.modules.doctor.dto.request;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record DoctorDiagnosticViewRequest(
        @NotNull UUID patientId,
        UUID reportId,
        @NotNull UUID orderId,
        @NotNull String department
) {
}
