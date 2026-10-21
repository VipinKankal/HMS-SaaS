package com.hms.modules.user.dto.response;

import java.util.UUID;

public record UserRoleSummary(
        UUID id,
        String code,
        String name
) { }
