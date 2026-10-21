package com.hms.modules.subscription.dto.response;

import java.util.UUID;

public record PlanFeatureResponse(
        UUID featureId,
        String featureCode,
        String featureName,
        Boolean enabled,
        String limitsJson
) { }