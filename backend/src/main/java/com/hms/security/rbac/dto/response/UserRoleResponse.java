package com.hms.security.rbac.dto.response;

import java.time.Instant;
import java.util.UUID;

public record UserRoleResponse(
        UUID id,
        UUID userId,
        UUID roleId,
        UUID organizationId,
        UUID branchId,
        String status,
        Instant assignedAt
) { }
