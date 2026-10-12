package com.hms.user;

import java.util.UUID;

public record UserBranchSummary(
        UUID id,
        String code,
        String name
) { }
