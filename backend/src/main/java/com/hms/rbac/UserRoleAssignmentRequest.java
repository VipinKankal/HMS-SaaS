package com.hms.rbac;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record UserRoleAssignmentRequest(
        @NotNull UUID roleId,
        UUID branchId
) { }
