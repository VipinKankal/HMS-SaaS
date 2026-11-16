package com.hms.modules.onboarding.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record SiteVisitCustomPlanRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank @Size(max = 2000) String description,
        @NotNull @DecimalMin("0.0") BigDecimal price,
        @NotBlank @Size(max = 40) String billingDuration,
        @NotNull @Min(1) Integer durationMonths,
        @NotNull List<@NotBlank @Size(max = 150) String> includedFeatures,
        @NotNull Map<String, Object> customFeaturesLimits,
        @NotBlank @Size(max = 4000) String terms
) { }
