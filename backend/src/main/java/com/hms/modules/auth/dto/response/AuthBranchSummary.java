package com.hms.modules.auth.dto.response;

import java.util.UUID;

public record AuthBranchSummary(
        UUID id,
        String name,
        String code
) {
}
