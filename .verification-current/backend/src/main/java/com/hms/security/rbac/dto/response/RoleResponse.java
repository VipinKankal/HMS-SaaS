package com.hms.security.rbac.dto.response;

import java.time.Instant;
import java.util.UUID;

public record RoleResponse(
        UUID id,
        UUID companyId,
        UUID organizationId,
        String code,
        String name,
        String description,
        String scopeType,
        Boolean systemRole,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }
