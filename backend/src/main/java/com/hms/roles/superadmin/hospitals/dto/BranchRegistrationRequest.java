package com.hms.roles.superadmin.hospitals.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

public record BranchRegistrationRequest(
        @NotNull UUID organizationId,
        @NotNull @jakarta.validation.constraints.NotBlank String planId,
        @NotEmpty List<@Valid BranchEntry> branches
) {
    public record BranchEntry(
            @NotNull @Size(max = 200) String name,
            @NotNull @Size(max = 30) String phone,
            @NotNull @jakarta.validation.constraints.Email @Size(max = 255) String email,
            @NotNull @Size(max = 255) String address,
            @NotNull @Size(max = 100) String city,
            @NotNull @Size(max = 100) String state,
            @NotNull @Size(max = 20) String pin,
            @Size(max = 100) String country,
            Boolean visitRequired,
            Boolean mainBranch,
            @Size(max = 2000) String waiverReason
    ) { }
}
