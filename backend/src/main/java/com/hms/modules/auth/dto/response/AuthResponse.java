package com.hms.modules.auth.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnore;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public record AuthResponse(
        String accessToken,
        String refreshToken,
        String tokenType,
        long expiresIn,
        AuthUserSummary user,
        AuthOrganizationSummary organization,
        List<AuthBranchSummary> branches,
        List<String> roles,
        List<String> permissions,
        List<String> features,
        @JsonIgnore UUID sessionId,
        @JsonIgnore List<UUID> revokedSessionIds,
        @JsonIgnore String recoverySecret,
        @JsonIgnore Instant recoveryExpiresAt
) {
    public AuthResponse(String accessToken, String refreshToken, String tokenType, long expiresIn,
                        AuthUserSummary user, AuthOrganizationSummary organization,
                        List<AuthBranchSummary> branches, List<String> roles,
                        List<String> permissions, List<String> features) {
        this(accessToken, refreshToken, tokenType, expiresIn, user, organization, branches, roles,
                permissions, features, null, List.of(), null, null);
    }

    @Override public String toString() { return "AuthResponse[redacted]"; }
}
