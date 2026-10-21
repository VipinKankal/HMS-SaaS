package com.hms.modules.auth.dto.response;

import java.util.List;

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
        List<String> features
) {
    @Override public String toString() { return "AuthResponse[redacted]"; }
}
