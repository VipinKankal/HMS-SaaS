package com.hms.master;

import java.time.Instant;
import java.util.UUID;

public record GenderMasterResponse(
        UUID id,
        String code,
        String name,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }
