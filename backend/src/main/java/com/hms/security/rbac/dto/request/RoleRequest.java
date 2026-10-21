package com.hms.security.rbac.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record RoleRequest(
        UUID companyId,
        UUID organizationId,
        @NotBlank @Size(max = 100) String code,
        @NotBlank @Size(max = 150) String name,
        @Size(max = 2000) String description,
        @NotBlank @Size(max = 30) String scopeType,
        @Size(max = 30) String status
) { }
