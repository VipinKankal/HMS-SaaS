package com.hms.rbac;

import java.util.List;
import java.util.UUID;

public record RolePermissionsResponse(
        UUID roleId,
        List<String> codes,
        List<PermissionResponse> permissions
) { }
