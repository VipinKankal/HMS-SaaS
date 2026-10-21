package com.hms.security.tenant;

import java.util.Optional;

/**
 * Thread-bound tenant scope used where an explicit context must be carried, e.g. background jobs.
 */
public final class TenantContextHolder {

    private static final ThreadLocal<TenantContext> CURRENT = new ThreadLocal<>();

    private TenantContextHolder() {
    }

    public static void set(TenantContext context) {
        CURRENT.set(context);
    }

    public static Optional<TenantContext> current() {
        return Optional.ofNullable(CURRENT.get());
    }

    public static TenantContext require() {
        TenantContext context = CURRENT.get();
        if (context == null) {
            throw new IllegalStateException("No tenant context is bound to the current thread.");
        }
        return context;
    }

    public static void clear() {
        CURRENT.remove();
    }
}
