package com.hms.modules.onboarding.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BranchOwnerPlanDecisionRequest(
        @NotBlank String decision,
        @Size(max = 2000) String reason
) { }
