package com.hms.modules.onboarding.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record BranchPaymentVerificationRequest(
        @NotNull Boolean verified,
        @Size(max = 2000) String notes
) { }
