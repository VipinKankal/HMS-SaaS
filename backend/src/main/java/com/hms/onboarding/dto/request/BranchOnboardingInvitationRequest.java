package com.hms.onboarding.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Request to send the hospital administrator invitation for an activated onboarding
 * (FLOW-03 Page 07). The recipient email is always derived from the saved onboarding
 * record and is NOT accepted from the client, enforcing the immutable admin email rule.
 */
public record BranchOnboardingInvitationRequest(
        @NotNull(message = "onboardingId is required")
        UUID onboardingId
) { }
