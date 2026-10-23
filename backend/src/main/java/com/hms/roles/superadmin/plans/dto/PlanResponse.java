package com.hms.roles.superadmin.plans.dto;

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
        Integer monthlyVisitLimit,
        Integer userLimit,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }
