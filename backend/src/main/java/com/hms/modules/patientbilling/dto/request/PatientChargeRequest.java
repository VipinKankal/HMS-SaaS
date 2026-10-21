package com.hms.modules.patientbilling.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;
import java.util.UUID;

public record PatientChargeRequest(
        @NotNull(message = "must not be null")
        UUID patientId,

        @NotNull(message = "must not be null")
        UUID serviceId,

        UUID opdVisitId,

        UUID admissionId,

        @NotNull(message = "must not be null")
        @DecimalMin(value = "0.001", message = "must be greater than zero")
        BigDecimal quantity
) { }