package com.hms.modules.onboarding.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.UUID;

public record SiteVisitReportSubmissionRequest(
        @NotBlank @Size(max = 10000) String report,
        UUID recommendedPlanId,
        UUID customPlanId
) { }
