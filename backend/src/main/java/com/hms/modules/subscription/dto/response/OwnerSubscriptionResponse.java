package com.hms.modules.subscription.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Subscription summary for a branch (FLOW-03 Page 05).
 */
public record OwnerSubscriptionResponse(
        UUID subscriptionId,
        UUID branchId,
        String branchName,
        UUID planId,
        String planName,
        String status,
        long visitsAllowance,
        long visitsConsumed,
        long visitsRemaining,
        long usagePercent,
        String billingCycle,
        Instant currentPeriodStart,
        Instant currentPeriodEnd,
        Instant renewalDate,
        BigDecimal price,
        String currencyCode,
        boolean topUpEligible,
        String topUpReason,
        Instant createdAt,
        boolean adminInvitationAvailable
) { }
