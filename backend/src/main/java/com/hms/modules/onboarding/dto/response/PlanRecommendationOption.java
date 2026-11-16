package com.hms.modules.onboarding.dto.response;

import java.math.BigDecimal;
import java.util.UUID;
import java.util.List;
import java.util.Map;

public record PlanRecommendationOption(UUID id, String name, BigDecimal price,
                                       String currencyCode, Integer bedCapacity,
                                       Integer monthlyVisitLimit, Integer userLimit,
                                       String billingCycle, Integer durationMonths,
                                       String description, Integer trialDays, BigDecimal setupFee,
                                       BigDecimal discountPercent, BigDecimal taxPercent,
                                       Integer gracePeriodDays, Integer yearlyVisitLimit,
                                       Integer storageLimitGb, List<String> modules,
                                       List<Map<String, Object>> includedFeatures,
                                       String terms) { }
