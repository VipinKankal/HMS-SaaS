package com.hms.modules.subscription.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record PlanResponse(
        UUID id,
        UUID companyId,
        String name,
        String code,
        String description,
        String billingCycle,
        BigDecimal price,
        String currencyCode,
        Integer trialDays,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }
