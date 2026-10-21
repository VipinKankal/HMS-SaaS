package com.hms.modules.provisioning.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record HospitalProvisioningRequest(
        @NotNull UUID companyId,
        @NotBlank @Size(max = 250) String name,
        @NotBlank @Size(max = 50) String code,
        @NotBlank @Email @Size(max = 255) String email,
        @Size(max = 30) String phone,
        @Size(max = 255) String addressLine1,
        @Size(max = 100) String city,
        @Size(max = 100) String state,
        @Size(max = 100) String country,
        @NotBlank String flow,
        UUID planId,
        @NotEmpty List<@Valid ProvisioningBranchRequest> branches,
        @NotBlank @Email @Size(max = 255) String ownerEmail
) { }
