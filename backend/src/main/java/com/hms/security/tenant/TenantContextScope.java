package com.hms.security.tenant;

import java.util.UUID;

/**
 * Runs a unit of work with an explicit tenant scope bound to the current thread (§56). Every
 * durable background job must execute its payload under the tenant context of the record it is
 * processing so any downstream tenant lookup behaves correctly and the context is always cleaned up.
 */
public final class TenantContextScope {

    private TenantContextScope() {
    }

    public static void run(UUID companyId, UUID organizationId, UUID branchId, UUID userId, Runnable action) {
        TenantContext previous = TenantContextHolder.current().orElse(null);
        TenantContextHolder.set(new TenantContext(companyId, organizationId, branchId, userId));
        try {
            action.run();
        } finally {
            if (previous == null) {
                TenantContextHolder.clear();
            } else {
                TenantContextHolder.set(previous);
            }
        }
    }

    public static void run(UUID organizationId, UUID branchId, UUID userId, Runnable action) {
        run(null, organizationId, branchId, userId, action);
    }
}