package com.hms.auth.dto.response;

import java.util.UUID;

public record AuthOrganizationSummary(
        UUID id,
        String name,
        String code
) {
}
