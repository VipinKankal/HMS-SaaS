package com.hms.security.rbac.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record UserRoleAssignmentRequest(
        @NotNull UUID roleId,
        UUID branchId
) { }
