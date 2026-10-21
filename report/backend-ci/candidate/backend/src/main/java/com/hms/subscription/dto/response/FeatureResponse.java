package com.hms.modules.subscription.dto.response;

import java.time.Instant;
import java.util.UUID;

public record FeatureResponse(
        UUID id,
        String code,
        String name,
        String description,
        String category,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }