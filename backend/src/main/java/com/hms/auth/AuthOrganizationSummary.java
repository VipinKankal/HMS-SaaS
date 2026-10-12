package com.hms.auth;

import java.util.UUID;

public record AuthOrganizationSummary(
        UUID id,
        String name,
        String code
) {
}
