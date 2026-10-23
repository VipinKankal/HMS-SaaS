package com.hms.roles.superadmin.plans.dto;

import java.util.UUID;

public record PlanFeatureResponse(
        UUID featureId,
        String featureCode,
        String featureName,
        Boolean enabled,
        String limitsJson
) { }