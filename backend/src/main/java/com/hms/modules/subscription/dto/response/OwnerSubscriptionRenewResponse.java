package com.hms.modules.subscription.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Result of an owner subscription renewal (manual period extension).
 */
public record OwnerSubscriptionRenewResponse(
        UUID subscriptionId,
        UUID branchId,
        String planName,
        String status,
        String billingCycle,
        Instant currentPeriodStart,
        Instant currentPeriodEnd,
    BigDecimal price,
        String currencyCode,
        Instant renewedAt
) { }
