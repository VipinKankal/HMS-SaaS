package com.hms.modules.saasbilling.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record SaasPaymentRequest(
        @NotNull(message = "must not be null")
        @Positive(message = "must be positive")
        @Digits(integer = 15, fraction = 4, message = "has an invalid format")
        BigDecimal amount,

        @Size(min = 3, max = 3, message = "must be a 3-letter ISO currency code")
        String currencyCode,

        @Size(max = 255, message = "must be at most 255 characters")
        String referenceNumber
) { }
