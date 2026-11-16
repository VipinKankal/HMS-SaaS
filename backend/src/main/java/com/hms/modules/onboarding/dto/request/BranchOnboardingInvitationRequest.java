package com.hms.modules.onboarding.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Administrator email selected by the Hospital Owner after the branch is activated. */
public record BranchOnboardingInvitationRequest(
        @NotBlank(message = "Hospital Admin email is required")
        @Email(message = "Enter a valid Hospital Admin email")
        @Size(max = 255)
        String email,
        @Size(max = 200) String adminName
) { }
