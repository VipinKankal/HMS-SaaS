package com.hms.subscription;

import java.util.UUID;

public record PlanFeatureResponse(
        UUID featureId,
        String featureCode,
        String featureName,
        Boolean enabled,
        String limitsJson
) { }