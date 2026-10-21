package com.hms.modules.clinical.dto.response;

import java.time.Instant;
import java.util.UUID;

public record DiagnosisMasterResponse(
        UUID id,
        String code,
        String name,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }