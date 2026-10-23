package com.hms.modules.onboarding.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BranchClientInterestRequest(
        @NotNull Boolean interested,
        @Size(max = 1000) String reason
) { }
