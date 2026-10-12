package com.hms.patientbilling;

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