package com.hms.modules.appointment.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record AppointmentMixedPaymentRequest(
        @NotEmpty(message = "At least one payment entry is required")
        List<@NotNull @Valid Entry> entries,
        @Size(max = 3, message = "must be a 3-letter currency code")
        String currencyCode) {

    public record Entry(
            @NotNull(message = "Payment method is required")
            UUID paymentMethodId,
            @NotNull(message = "Amount is required")
            @Positive(message = "Amount must be greater than zero")
            BigDecimal amount,
            @Size(max = 255, message = "Transaction reference must be at most 255 characters")
            String referenceNumber) {
    }
}
