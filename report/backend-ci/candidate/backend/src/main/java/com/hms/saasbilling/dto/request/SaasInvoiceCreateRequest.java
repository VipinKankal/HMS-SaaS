package com.hms.modules.saasbilling.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record SaasInvoiceCreateRequest(
        UUID companyId,
        UUID organizationId,
        UUID branchId,
        UUID subscriptionId,
        Instant dueAt,

        @Size(max = 100, message = "must be at most 100 characters")
        String couponCode,

        @Size(max = 50, message = "must be at most 50 characters")
        String discountType,

        @Size(max = 500, message = "must be at most 500 characters")
        String discountDescription,

        @DecimalMin(value = "0.0", message = "must be non-negative")
        @Digits(integer = 4, fraction = 4, message = "has an invalid format")
        BigDecimal discountPercentage,

        @DecimalMin(value = "0.0", message = "must be non-negative")
        @Digits(integer = 15, fraction = 4, message = "has an invalid format")
        BigDecimal discountAmount,

        @PositiveOrZero(message = "must be non-negative")
        @Digits(integer = 4, fraction = 4, message = "has an invalid format")
        BigDecimal taxRate,

        @Size(max = 100, message = "must be at most 100 characters")
        String taxName,

        @Size(max = 50, message = "must be at most 50 characters")
        String taxCode,

        @NotEmpty(message = "must not be empty")
        @Valid
        List<SaasInvoiceItemRequest> items
) { }
