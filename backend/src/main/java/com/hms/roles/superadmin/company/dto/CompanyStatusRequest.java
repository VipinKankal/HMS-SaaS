package com.hms.roles.superadmin.company.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CompanyStatusRequest(
        @NotBlank @Size(max = 30) String status
) { }
