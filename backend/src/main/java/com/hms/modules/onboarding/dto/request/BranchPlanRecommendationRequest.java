package com.hms.modules.onboarding.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record BranchPlanRecommendationRequest(
        @NotNull UUID planId,
        @Size(max = 2000) String reason,
        UUID inspectionId
) { }
