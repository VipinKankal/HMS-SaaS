package com.hms.modules.breakglass.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.breakglass.entity.BreakGlassGrant;
public record BreakGlassGrantResponse(
        UUID id,
        String scope,
        String reason,
        Instant grantedAt,
        Instant expiresAt,
        Instant revokedAt,
        boolean active
) {
    public static BreakGlassGrantResponse from(BreakGlassGrant grant) {
        return new BreakGlassGrantResponse(grant.getId(), grant.getScope().name(), grant.getReason(),
                grant.getGrantedAt(), grant.getExpiresAt(), grant.getRevokedAt(), grant.isActive(Instant.now()));
    }
}