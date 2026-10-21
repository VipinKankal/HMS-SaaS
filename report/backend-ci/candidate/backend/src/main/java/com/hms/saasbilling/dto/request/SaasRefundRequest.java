package com.hms.modules.saasbilling.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record SaasRefundRequest(
        @NotNull(message = "must not be null")
        UUID saasPaymentId,

        @NotNull(message = "must not be null")
        @Positive(message = "must be positive")
        @DecimalMin(value = "0.0", inclusive = false, message = "must be positive")
        @Digits(integer = 15, fraction = 4, message = "has an invalid format")
        BigDecimal amount,

        @Size(max = 500, message = "must be at most 500 characters")
        String reason
) { }
