package com.hms.modules.auth.dto.response;

import java.util.UUID;

/** Branch identity fields are preserved; clients use the returned token for subsequent requests. */
public record BranchSelectionResponse(UUID id, String name, String code, String accessToken, String tokenType, long expiresIn) {
    @Override public String toString() { return "BranchSelectionResponse[redacted]"; }
}
