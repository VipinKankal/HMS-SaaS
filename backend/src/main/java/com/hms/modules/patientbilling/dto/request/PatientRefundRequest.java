package com.hms.modules.patientbilling.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record PatientRefundRequest(
        @NotNull(message = "must not be null")
        UUID patientPaymentId,

        @NotNull(message = "must not be null")
        UUID refundMethodId,

        @NotNull(message = "must not be null")
        @DecimalMin(value = "0.001", message = "must be greater than zero")
        BigDecimal amount,

        @Size(max = 500, message = "must be at most 500 characters")
        String reason
) { }