package com.hms.modules.auth.dto.response;

import java.util.UUID;

public record AuthUserSummary(
        UUID id,
        String email,
        String firstName,
        String lastName,
        UUID organizationId
) {
}
