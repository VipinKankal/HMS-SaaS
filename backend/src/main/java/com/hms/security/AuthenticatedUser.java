package com.hms.security;

import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.hms.security.tenant.TenantContext;
/**
 * Server-trusted identity derived from the validated access token.
 */
public record AuthenticatedUser(
        UUID userId,
        UUID organizationId,
        UUID branchId,
        Set<String> roles,
        Set<String> permissions,
        long tokenVersion,
        ProductCode productCode,
        UUID sessionId,
        String refreshGeneration
) {

    public AuthenticatedUser(UUID userId, UUID organizationId, UUID branchId,
                             Set<String> roles, Set<String> permissions, long tokenVersion) {
        this(userId, organizationId, branchId, roles, permissions, tokenVersion,
                organizationId == null ? null : ProductCode.HMS, null, null);
    }

    public AuthenticatedUser(UUID userId, UUID organizationId, UUID branchId,
                             Set<String> roles, Set<String> permissions, long tokenVersion,
                             ProductCode productCode) {
        this(userId, organizationId, branchId, roles, permissions, tokenVersion, productCode, null, null);
    }

    public AuthenticatedUser {
        if (userId == null) {
            throw new IllegalArgumentException("userId is required");
        }
        roles = roles == null ? Set.of() : Set.copyOf(roles);
        permissions = permissions == null ? Set.of() : Set.copyOf(permissions);
        if (organizationId == null && productCode != null) {
            throw new IllegalArgumentException("platform identity cannot carry a product scope");
        }
        if (organizationId != null && productCode == null) {
            throw new IllegalArgumentException("tenant identity requires a product scope");
        }
    }

    public boolean hasRole(String role) {
        return roles.contains(role);
    }

    public boolean hasPermission(String permission) {
        return permissions.contains(permission);
    }

    public TenantContext tenant() {
        return new TenantContext(organizationId, branchId, userId, productCode);
    }

    public Optional<UUID> organization() {
        return Optional.ofNullable(organizationId);
    }

    public Optional<UUID> branch() {
        return Optional.ofNullable(branchId);
    }
}
