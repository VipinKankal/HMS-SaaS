package com.hms.modules.staff.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Authorized staff role change. */
public record StaffRoleChangeRequest(
        @NotBlank @Size(max = 100) String roleCode
) { }
