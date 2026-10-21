package com.hms.security.rbac.dto.request;

import jakarta.validation.constraints.NotNull;

import java.util.List;

public record RolePermissionUpdateRequest(
        @NotNull List<String> permissionCodes
) { }
