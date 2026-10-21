package com.hms.modules.patientbilling.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PatientPaymentTransactionRequest(
        @NotBlank(message = "must not be blank")
        @Size(max = 100, message = "must be at most 100 characters")
        String gatewayName,

        @Size(max = 255, message = "must be at most 255 characters")
        String gatewayRequestId,

        @Size(max = 255, message = "must be at most 255 characters")
        String transactionReference,

        @jakarta.validation.constraints.DecimalMin(value = "0.001", message = "must be greater than zero")
        BigDecimal amount
) { }