package com.hms.modules.onboarding.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Hospital-owner branch setup request. Tenant identity is derived from the JWT. */
public record BranchOnboardingCreateRequest(
        UUID organizationId,
        @NotBlank @Size(max = 200) String branchName,
        @Size(max = 50) String branchCode,
        @NotBlank @Size(max = 50) String branchType,
        @NotBlank @Size(max = 30) String phone,
        @Email @Size(max = 255) String email,
        @NotBlank @Size(max = 255) String addressLine1,
        @NotBlank @Size(max = 100) String city,
        @NotBlank @Size(max = 100) String state,
        @NotBlank @Size(max = 20) String postalCode,
        @Size(max = 500) String mapsLink,
        @Size(max = 30) String setupType,
        @Min(0) Integer expectedDoctors,
        @Min(0) Integer expectedStaff,
        @Min(0) Integer bedCapacity,
        @NotNull @Min(0) Integer monthlyVisitsEstimate,
        @NotNull @Min(0) Integer systemUsersEstimate,
        Boolean admitsPatients,
        LocalDate expectedOpeningDate,
        List<@Size(max = 30) String> facilities,
        @Size(max = 100) String registrationNumber,
        @Size(max = 200) String visitContactName,
        @Size(max = 30) String visitContactMobile,
        LocalDate preferredVisitDate,
        @Size(max = 2000) String notes,
        @NotNull UUID planId
) { }
