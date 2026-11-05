package com.hms.modules.subscription.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SubscriptionResponse(
        UUID id,
        String code,
        UUID organizationId,
        UUID branchId,
        UUID planId,
        String status,
        Instant startAt,
        Instant trialEndAt,
        Instant currentPeriodStart,
        Instant currentPeriodEnd,
        Instant cancelledAt,
        Instant expiredAt,
        BigDecimal priceSnapshot,
        String currencyCode,
        Instant createdAt,
        Instant updatedAt,
        Instant activationRequestedAt,
        UUID activationRequestedBy
) { }
