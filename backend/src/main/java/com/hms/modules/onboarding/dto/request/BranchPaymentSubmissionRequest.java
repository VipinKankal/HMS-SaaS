package com.hms.modules.onboarding.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record BranchPaymentSubmissionRequest(
        @NotBlank @Size(max = 255) String transactionId,
        @NotBlank @Size(max = 500) String receiptReference
) { }
