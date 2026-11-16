package com.hms.security;

import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.UUID;

import com.hms.common.exception.AuthorizationException;
import com.hms.common.exception.UnauthorizedException;
import com.hms.security.tenant.TenantContext;
/**
 * Central authority evaluation for protected business operations.
 */
@Component
public class AuthorizationService {

    /**
     * Returns the authenticated identity or fails with 401.
     */
    public AuthenticatedUser currentUser() {
        return currentUserOptional().orElseThrow(() ->
                new UnauthorizedException("UNAUTHORIZED", "Authentication is required"));
    }

    public Optional<AuthenticatedUser> currentUserOptional() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }
        if (authentication.getPrincipal() instanceof AuthenticatedUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    public TenantContext currentTenant() {
        return currentUser().tenant();
    }

    /** Requires a tenant identity resolved for the requested product boundary. */
    public void requireProduct(ProductCode productCode) {
        AuthenticatedUser user = currentUser();
        if (productCode == null || !productCode.active() || !productCode.equals(user.productCode())) {
            throw new AuthorizationException("PRODUCT_ACCESS_DENIED",
                    "Authenticated identity is not authorized for this product");
        }
    }

    /** Guard for current HMS business endpoints. */
    public void requireHmsProduct() {
        requireProduct(ProductCode.HMS);
    }

    public UUID currentUserId() {
        return currentUser().userId();
    }

    public UUID requireOrganizationId() {
        return currentUser().organization().orElseThrow(() ->
                new AuthorizationException("ORGANIZATION_CONTEXT_REQUIRED", "No organization context is available"));
    }

    public UUID requireBranchId() {
        return currentUser().branch().orElseThrow(() ->
                new AuthorizationException("BRANCH_CONTEXT_REQUIRED", "No branch context is available"));
    }

    public boolean hasPermission(String permission) {
        AuthenticatedUser user = currentUser();
        return user.hasRole("SUPER_ADMIN") || user.hasPermission(permission);
    }

    public boolean hasRole(String role) {
        return currentUser().hasRole(role);
    }

    public void requirePermission(String permission) {
        if (!hasPermission(permission)) {
            throw new AuthorizationException("ACCESS_DENIED", "Missing required permission: " + permission);
        }
    }

    public void requireAnyPermission(String... permissions) {
        AuthenticatedUser user = currentUser();
        if (user.hasRole("SUPER_ADMIN")) {
            return;
        }
        for (String permission : permissions) {
            if (user.hasPermission(permission)) {
                return;
            }
        }
        throw new AuthorizationException("ACCESS_DENIED", "Missing a required permission");
    }

    public void requireRole(String role) {
        if (!hasRole(role)) {
            throw new AuthorizationException("ACCESS_DENIED", "Missing required role: " + role);
        }
    }

    public void requireAnyRole(String... roles) {
        AuthenticatedUser user = currentUser();
        for (String role : roles) {
            if (user.hasRole(role)) {
                return;
            }
        }
        throw new AuthorizationException("ACCESS_DENIED", "Missing a required role");
    }

    /**
     * Returns true if there is an authenticated user in the security context.
     */
    public boolean hasAuthentication() {
        return currentUserOptional().isPresent();
    }

    /**
     * Ensures the authenticated user belongs to the given organization, otherwise 403.
     */
    public void requireOrganizationMatch(UUID organizationId) {
        UUID current = requireOrganizationId();
        if (organizationId == null || !current.equals(organizationId)) {
            throw new AuthorizationException("ORGANIZATION_ACCESS_DENIED",
                    "Resource belongs to a different organization");
        }
    }
}
