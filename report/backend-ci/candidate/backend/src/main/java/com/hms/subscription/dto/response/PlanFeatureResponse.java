package com.hms.subscription.dto.response;

import java.util.UUID;

public record PlanFeatureResponse(
        UUID featureId,
        String featureCode,
        String featureName,
        Boolean enabled,
        String limitsJson
) { }