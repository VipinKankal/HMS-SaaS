package com.hms.common.security;

import java.util.List;

/** Claims required by the backend JWT specification; branch context is optional where not applicable. */
public record JwtAccessTokenClaims(
        String subject,
        String userId,
        String organizationId,
        String branchId,
        List<String> roles,
        long tokenVersion
) {
    public JwtAccessTokenClaims {
        if (subject == null || subject.isBlank() || userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("JWT subject and userId are required.");
        }
        if (roles == null) {
            throw new IllegalArgumentException("JWT roles must be provided.");
        }
        roles = List.copyOf(roles);
    }
}
