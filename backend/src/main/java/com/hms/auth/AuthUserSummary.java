package com.hms.auth;

import java.util.UUID;

public record AuthUserSummary(
        UUID id,
        String email,
        String firstName,
        String lastName,
        UUID organizationId
) {
}
