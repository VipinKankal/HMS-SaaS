package com.hms.modules.onboarding.dto.request;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.UUID;

public record BranchVisitCompletionRequest(
        @Size(max = 2000) String notes,
        @Size(max = 10000) String verificationReport,
        UUID recommendedPlanId,
        @Size(max = 100) String customPlanName,
        @DecimalMin("0.0") BigDecimal customPlanPrice,
        @Min(0) Integer customPlanMonthlyVisitLimit,
        @Min(0) Integer customPlanUserLimit,
        @Pattern(regexp = "MONTHLY|YEARLY") String customPlanBillingCycle,
        @Pattern(regexp = "[A-Za-z]{3}") String customPlanCurrencyCode,
        @Min(0) Integer customPlanTrialDays,
        @Size(max = 2000) String customPlanDescription
) { }
