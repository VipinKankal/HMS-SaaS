package com.hms.modules.onboarding.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Request to initiate subscription payment for a pending branch onboarding (FLOW-03 Page 06).
 * Payment verification happens server-side through the existing trusted payment webhook.
 */
public record BranchOnboardingPaymentRequest(
        @NotNull(message = "onboardingId is required")
        UUID onboardingId
) { }
