package com.hms.roles.superadmin.plans.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Pattern;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.List;

public record PlanRequest(
        @NotNull UUID companyId,
        @NotBlank @Size(max = 100) String name,
        @Size(max = 50) String code,
        @Size(max = 4000) String description,
        @NotBlank @Size(max = 30) String billingCycle,
        @Min(1) Integer durationMonths,
        @NotNull @DecimalMin(value = "0.0") BigDecimal price,
        @DecimalMin(value = "0.0") BigDecimal yearlyPrice,
        @NotBlank @Pattern(regexp = "[A-Za-z]{3}") String currencyCode,
        @NotNull @Min(0) Integer trialDays,
        @Min(0) Integer monthlyVisitLimit,
        @Min(0) Integer userLimit,
        @Pattern(regexp = "DRAFT|ACTIVE|INACTIVE") String status,
        @Size(max = 50) List<@NotBlank @Size(max = 100) String> modules,
        @Pattern(regexp = "STANDARD|CUSTOM|ENTERPRISE") String category,
        @DecimalMin("0.0") BigDecimal setupFee,
        @DecimalMin("0.0") BigDecimal discountPercent,
        @DecimalMin("0.0") BigDecimal taxPercent,
        @Min(0) Integer gracePeriodDays,
        @Min(0) Integer yearlyVisitLimit,
        @NotNull @Min(1) Integer storageLimitGb
) {
    public PlanRequest(UUID companyId, String name, String code, String description, String billingCycle,
                       BigDecimal price, String currencyCode, Integer trialDays, Integer monthlyVisitLimit,
                       Integer userLimit, String status) {
        this(companyId, name, code, description, billingCycle, null, price, null, currencyCode, trialDays,
                monthlyVisitLimit, userLimit, status, List.of(), "STANDARD", null, null, null, 0, null, 1);
    }
}
