package com.hms.security.rbac.dto.response;

import java.util.List;
import java.util.UUID;

import com.hms.security.rbac.PermissionResponse;
public record RolePermissionsResponse(
        UUID roleId,
        List<String> codes,
        List<PermissionResponse> permissions
) { }
