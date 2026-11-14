package com.hms.security.tenant;

import java.util.UUID;
import com.hms.security.ProductCode;

/**
 * Server-derived tenant scope for the current operation. Never populated from client input.
 */
public record TenantContext(
        UUID organizationId,
        UUID branchId,
        UUID userId,
        ProductCode productCode
) {
    public TenantContext(UUID organizationId, UUID branchId, UUID userId) {
        this(organizationId, branchId, userId, organizationId == null ? null : ProductCode.HMS);
    }
}
