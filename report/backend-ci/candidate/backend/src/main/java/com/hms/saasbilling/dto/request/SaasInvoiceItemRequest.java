package com.hms.modules.saasbilling.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record SaasInvoiceItemRequest(
        UUID planId,

        @NotBlank(message = "must not be blank")
        @Size(max = 500, message = "must be at most 500 characters")
        String description,

        @NotNull(message = "must not be null")
        @Positive(message = "must be positive")
        @Digits(integer = 12, fraction = 3, message = "has an invalid format")
        BigDecimal quantity,

        @NotNull(message = "must not be null")
        @PositiveOrZero(message = "must be non-negative")
        @Digits(integer = 15, fraction = 4, message = "has an invalid format")
        BigDecimal unitPrice
) { }
