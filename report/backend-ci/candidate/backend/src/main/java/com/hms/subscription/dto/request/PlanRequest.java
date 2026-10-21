package com.hms.modules.subscription.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.util.UUID;

public record PlanRequest(
        @NotNull UUID companyId,
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 50) String code,
        @Size(max = 4000) String description,
        @NotBlank @Size(max = 30) String billingCycle,
        @NotNull BigDecimal price,
        @NotBlank @Size(max = 3) String currencyCode,
        @NotNull Integer trialDays,
        @Size(max = 30) String status
) { }
