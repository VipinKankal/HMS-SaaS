package com.hms.modules.subscription.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

public record SubscriptionAddOnResponse(
        UUID id, UUID addOnId, String name, String code, String status,
        BigDecimal priceSnapshot, Instant createdAt) { }
