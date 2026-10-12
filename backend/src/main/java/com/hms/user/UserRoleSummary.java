package com.hms.user;

import java.util.UUID;

public record UserRoleSummary(
        UUID id,
        String code,
        String name
) { }
