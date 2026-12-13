package com.hms.modules.patientbilling.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record PatientPaymentRequest(
        @NotNull(message = "must not be null")
        UUID paymentMethodId,

        @NotNull(message = "must not be null")
        @DecimalMin(value = "0.001", message = "must be greater than zero")
        BigDecimal amount,

        @NotBlank(message = "must not be blank")
        @Size(min = 3, max = 3, message = "must be a 3-letter currency code")
        String currencyCode,

        @Size(max = 255, message = "must be at most 255 characters")
        String referenceNumber
) { }