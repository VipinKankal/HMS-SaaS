package com.hms.modules.patientbilling.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

public record PatientBillCreateRequest(
        @NotNull(message = "must not be null")
        UUID patientId,

        @NotEmpty(message = "must not be empty")
        @Size(max = MAX_CHARGE_IDS, message = "must contain at most " + MAX_CHARGE_IDS + " charge ids")
        List<UUID> chargeIds,

        UUID opdVisitId,

        UUID admissionId,

        @Size(max = 50, message = "must be at most 50 characters")
        String discountType,

        @Size(max = 500, message = "must be at most 500 characters")
        String discountDescription,

        @DecimalMin(value = "0.0", message = "must be non-negative")
        BigDecimal discountPercentage,

        @DecimalMin(value = "0.0", message = "must be non-negative")
        BigDecimal discountAmount,

        @PositiveOrZero(message = "must be non-negative")
        BigDecimal taxRate
) {
    public static final int MAX_CHARGE_IDS = 200;
}