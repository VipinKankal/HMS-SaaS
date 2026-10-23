package com.hms.modules.onboarding.dto.response;

import java.math.BigDecimal;
import java.util.UUID;

public record PlanRecommendationOption(UUID id, String name, BigDecimal price,
                                       String currencyCode, Integer bedCapacity,
                                       Integer monthlyVisitLimit, Integer userLimit,
                                       String billingCycle) { }
