package com.hms.modules.pricing.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Creates a new immutable price version for an owner-managed service.
 * A future effectiveFrom schedules the version; otherwise it activates
 * immediately and the live catalog price is updated.
 */
public record ServicePriceVersionCreateRequest(
        @NotBlank(message = "serviceKind is required")
        String serviceKind,

        @NotNull(message = "serviceId is required")
        UUID serviceId,

        UUID branchId,

        UUID appointmentTypeId,

        @NotNull(message = "price is required")
        @DecimalMin(value = "0", message = "price must not be negative")
        BigDecimal price,

        String currencyCode,

        @Size(max = 500, message = "changeReason must be at most 500 characters")
        String changeReason,

        Instant effectiveFrom
) { }
