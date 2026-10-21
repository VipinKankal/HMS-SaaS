package com.hms.modules.patientbilling.dto.response;

import java.time.Instant;
import java.util.UUID;

public record PaymentMethodResponse(
        UUID id,
        UUID organizationId,
        String name,
        String code,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }