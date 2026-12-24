package com.hms.modules.clinical.dto.response;

import java.time.Instant;
import java.util.UUID;

public record InvestigationItemResponse(
        UUID id,
        String name,
        String modality,
        String source,
        UUID catalogItemId,
        String notes,
        boolean catalogRequested,
        String catalogRequestStatus,
        Instant createdAt
) { }
