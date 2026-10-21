package com.hms.modules.subscription.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SubscriptionRequest(
        @NotNull UUID organizationId,
        UUID branchId,
        @NotNull UUID planId,
        @Size(max = 30) String status,
        Instant startAt,
        Instant trialEndAt,
        Instant currentPeriodStart,
        Instant currentPeriodEnd,
        BigDecimal priceSnapshot,
        @Size(max = 3) String currencyCode
) { }