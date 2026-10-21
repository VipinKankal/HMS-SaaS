package com.hms.modules.onboarding.dto.request;

import jakarta.validation.constraints.Size;

public record BranchVisitCompletionRequest(@Size(max = 2000) String notes) { }
