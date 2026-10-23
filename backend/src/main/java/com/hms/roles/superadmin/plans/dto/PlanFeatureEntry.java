package com.hms.roles.superadmin.plans.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record PlanFeatureEntry(
        UUID featureId,
        @Size(max = 100) String featureCode,
        @NotNull Boolean enabled,
        String limitsJson
) { }