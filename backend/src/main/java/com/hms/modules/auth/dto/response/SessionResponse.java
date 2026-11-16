package com.hms.modules.auth.dto.response;

import java.time.Instant;
import java.util.UUID;

import com.hms.modules.user.entity.RefreshToken;
/**
 * A single active server-side session (backed by a refresh token) as shown to its owner.
 * Only advisory client metadata is exposed; the token hash is never returned (spec 39).
 */
public record SessionResponse(
        UUID id,
        Instant createdAt,
        Instant expiresAt,
        Instant lastUsedAt,
        String ipAddress,
        String location,
        String userAgent,
        boolean current
) {
    public static SessionResponse from(RefreshToken token) {
        return from(token, null, "Location unavailable");
    }
    public static SessionResponse from(RefreshToken token, UUID currentSessionId) {
        return from(token, currentSessionId, "Location unavailable");
    }
    public static SessionResponse from(RefreshToken token, UUID currentSessionId, String location) {
        return new SessionResponse(
                token.getId(),
                token.getCreatedAt(),
                token.getExpiresAt(),
                token.getLastUsedAt(),
                token.getIpAddress(),
                location, token.getUserAgent(), token.getId().equals(currentSessionId));
    }
}
