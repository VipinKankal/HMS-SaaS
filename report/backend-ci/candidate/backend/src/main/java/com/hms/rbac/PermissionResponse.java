package com.hms.security.rbac;

import java.time.Instant;
import java.util.UUID;

public record PermissionResponse(
        UUID id,
        String code,
        String name,
        String module,
        String action,
        String description,
        String status,
        Instant createdAt
) { }
