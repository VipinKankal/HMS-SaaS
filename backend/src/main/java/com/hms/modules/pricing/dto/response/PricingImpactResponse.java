package com.hms.modules.pricing.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Pricing impact analytics for one price version. Money columns are strictly
 * separated into billed / collected / refunded and are computed from real
 * patient billing data (patient_bill_items joined to patient_charges linked to
 * the billable service catalog entry). They are zero when the catalog item is
 * not yet linked to a billable service (linkedBillableServices = 0).
 */
public record PricingImpactResponse(
        UUID versionId,
        String serviceKind,
        UUID serviceId,
        String serviceName,
        String serviceCode,
        UUID branchId,
        BigDecimal previousPrice,
        BigDecimal currentPrice,
        String currencyCode,
        Instant effectiveFrom,
        Instant periodStart,
        Instant periodEnd,
        long usageCount,
        String usageLabel,
        BigDecimal orderedValue,
        BigDecimal estimatedValue,
        BigDecimal billedAmount,
        BigDecimal collectedAmount,
        BigDecimal refundedAmount,
        BigDecimal netCollectedAmount,
        long billCount,
        long linkedBillableServices,
        Instant asOf
) { }
