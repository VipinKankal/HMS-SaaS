package com.hms.ipd;

import java.time.Instant;
import java.util.UUID;

public record AdmissionTypeResponse(
        UUID id,
        UUID organizationId,
        String name,
        String code,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }
