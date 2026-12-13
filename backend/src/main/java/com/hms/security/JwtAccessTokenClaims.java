package com.hms.security;

import java.util.List;

/** Claims required by the backend JWT specification; branch context is optional where not applicable. */
public record JwtAccessTokenClaims(
        String subject,
        String userId,
        String organizationId,
        String branchId,
        List<String> roles,
        List<String> permissions,
        long tokenVersion,
        String sessionId,
        ProductCode productCode,
        String refreshGeneration
) {
    public JwtAccessTokenClaims(String subject, String userId, String organizationId,
                                String branchId, List<String> roles, List<String> permissions,
                                long tokenVersion, String sessionId) {
        this(subject, userId, organizationId, branchId, roles, permissions, tokenVersion, sessionId,
                organizationId == null ? null : ProductCode.HMS, null);
    }

    public JwtAccessTokenClaims(String subject, String userId, String organizationId,
                                String branchId, List<String> roles, List<String> permissions,
                                long tokenVersion, String sessionId, ProductCode productCode) {
        this(subject, userId, organizationId, branchId, roles, permissions, tokenVersion, sessionId,
                productCode, null);
    }
    public JwtAccessTokenClaims {
        if (subject == null || subject.isBlank() || userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("JWT subject and userId are required.");
        }
        if (roles == null) {
            throw new IllegalArgumentException("JWT roles must be provided.");
        }
        roles = List.copyOf(roles);
        permissions = permissions == null ? List.of() : List.copyOf(permissions);
    }

    public JwtAccessTokenClaims(String subject, String userId, String organizationId,
                                String branchId, List<String> roles, List<String> permissions, long tokenVersion) {
        this(subject, userId, organizationId, branchId, roles, permissions, tokenVersion, null,
                organizationId == null ? null : ProductCode.HMS);
    }

    /** Backward-compatible constructor without permission claims. */
    public JwtAccessTokenClaims(
            String subject,
            String userId,
            String organizationId,
            String branchId,
            List<String> roles,
            long tokenVersion
    ) {
        this(subject, userId, organizationId, branchId, roles, List.of(), tokenVersion, null);
    }
}
