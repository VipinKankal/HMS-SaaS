package com.hms.modules.user.dto.response;

import java.util.UUID;

public record UserBranchSummary(
        UUID id,
        String code,
        String name
) { }
