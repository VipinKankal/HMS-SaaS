package com.hms.common.security;

import com.hms.common.tenant.TenantContext;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Server-trusted identity derived from the validated access token.
 */
public record AuthenticatedUser(
        UUID userId,
        UUID companyId,
        UUID organizationId,
        UUID branchId,
        Set<String> roles,
        Set<String> permissions,
        long tokenVersion
) {

    public AuthenticatedUser {
        if (userId == null) {
            throw new IllegalArgumentException("userId is required");
        }
        roles = roles == null ? Set.of() : Set.copyOf(roles);
        permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
    }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }

    public boolean hasPermission(String permission) {
        return permissions.contains(permission);
    }

    public TenantContext tenant() {
        return new TenantContext(companyId, organizationId, branchId, userId);
    }

    public Optional<UUID> organization() {
        return Optional.ofNullable(organizationId);
    }

    public Optional<UUID> branch() {
        return Optional.ofNullable(branchId);
    }
}
