package com.hms.onboarding.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

/**
 * Request to atomically create a new branch together with a pending subscription and
 * save the immutable hospital administrator invitation email (FLOW-03 Page 04).
 */
public record BranchOnboardingCreateRequest(
        @NotNull(message = "organizationId is required")
        UUID organizationId,

        @NotBlank(message = "branchName is required")
        @Size(max = 200, message = "branchName must be at most 200 characters")
        String branchName,

        @NotBlank(message = "branchCode is required")
        @Size(max = 50, message = "branchCode must be at most 50 characters")
        String branchCode,

        @Size(max = 255)
        String addressLine1,

        @Size(max = 255)
        String addressLine2,

        @Size(max = 100)
        String city,

        @Size(max = 100)
        String state,

        @Size(max = 100)
        String country,

        @Size(max = 20)
        String postalCode,

        @Size(max = 30)
        String phone,

        @Size(max = 255)
        String email,

        @Size(max = 100)
        String timezone,

        @NotNull(message = "planId is required")
        UUID planId,

        @NotBlank(message = "adminEmail is required")
        @Email(message = "adminEmail must be a valid email address")
        @Size(max = 255, message = "adminEmail must be at most 255 characters")
        String adminEmail
) { }
