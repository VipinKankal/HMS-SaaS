package com.hms.modules.pricing.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Pricing catalog listing for FLOW-08 Service & Pricing Management.
 */
public record PricingCatalogResponse(
        String serviceKind,
        UUID branchId,
        String currencyCode,
        Instant asOf,
        List<CatalogItem> items
) {

    public record CatalogItem(
            UUID serviceId,
            String code,
            String name,
            String description,
            String status,
            BigDecimal currentPrice,
            BigDecimal previousPrice,
            UUID activeVersionId,
            Instant priceEffectiveFrom,
            String specialization,
            UUID doctorUserId,
            BigDecimal upcomingPrice,
            Instant upcomingEffectiveFrom,
            String pricingStatus
    ) { }
}
