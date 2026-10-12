package com.hms.auth;

import java.util.UUID;

public record AuthBranchSummary(
        UUID id,
        String name,
        String code
) {
}
