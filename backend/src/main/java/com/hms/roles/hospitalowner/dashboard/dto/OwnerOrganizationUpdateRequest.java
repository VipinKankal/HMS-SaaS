package com.hms.roles.hospitalowner.dashboard.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OwnerOrganizationUpdateRequest(
        @NotBlank @Size(max = 250) String name,
        @NotBlank @Email @Size(max = 255) String email) { }
