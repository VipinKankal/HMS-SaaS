package com.hms.roles.superadmin.features.dto;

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