package com.hms.auth.dto.response;

import java.util.UUID;

public record AuthBranchSummary(
        UUID id,
        String name,
        String code
) {
}
