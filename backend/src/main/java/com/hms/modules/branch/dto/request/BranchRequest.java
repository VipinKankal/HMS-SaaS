package com.hms.modules.branch.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record BranchRequest(
        @NotNull UUID organizationId,
        @NotBlank @Size(max = 200) String name,
        @Size(max = 50) String code,
        @Size(max = 100) String registrationNumber,
        @Size(max = 30) String phone,
        @Size(max = 255) String email,
        @Size(max = 255) String addressLine1,
        @Size(max = 255) String addressLine2,
        @Size(max = 100) String city,
        @Size(max = 100) String state,
        @Size(max = 100) String country,
        @Size(max = 20) String postalCode,
        @NotBlank @Size(max = 100) String timezone,
        @NotBlank @Size(max = 30) String status,
        Boolean mainBranch
) { }
