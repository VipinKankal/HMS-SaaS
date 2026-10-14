package com.hms.rbac.dto.response;

import java.util.List;
import java.util.UUID;

import com.hms.rbac.PermissionResponse;
public record RolePermissionsResponse(
        UUID roleId,
        List<String> codes,
        List<PermissionResponse> permissions
) { }
