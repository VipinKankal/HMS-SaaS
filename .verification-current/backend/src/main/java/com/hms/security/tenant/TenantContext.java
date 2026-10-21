package com.hms.security.tenant;

import java.util.UUID;

/**
 * Server-derived tenant scope for the current operation. Never populated from client input.
 */
public record TenantContext(
        UUID companyId,
        UUID organizationId,
        UUID branchId,
        UUID userId
) {
}
