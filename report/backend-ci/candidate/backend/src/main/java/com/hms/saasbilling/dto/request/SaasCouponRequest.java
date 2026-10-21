package com.hms.modules.saasbilling.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SaasCouponRequest(
        UUID companyId,

        @NotBlank(message = "must not be blank")
        @Size(max = 100, message = "must be at most 100 characters")
        String code,

        @Size(max = 150, message = "must be at most 150 characters")
        String name,

        @NotBlank(message = "must not be blank")
        @Size(max = 50, message = "must be at most 50 characters")
        String discountType,

        @NotNull(message = "must not be null")
        @DecimalMin(value = "0.0", message = "must be non-negative")
        @Digits(integer = 15, fraction = 4, message = "has an invalid format")
        BigDecimal discountValue,

        @Positive(message = "must be positive")
        @Digits(integer = 15, fraction = 4, message = "has an invalid format")
        BigDecimal maxDiscountAmount,

        @Positive(message = "must be positive")
        Integer maxTotalUsages,

        @Positive(message = "must be positive")
        Integer maxUsagesPerOrganization,

        Instant validFrom,
        Instant validTo,

        @Size(max = 30, message = "must be at most 30 characters")
        String status
) { }
