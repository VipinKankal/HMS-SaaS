package com.hms.organization.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record OrganizationStatusRequest(
        @NotBlank @Size(max = 30) String status
) { }
