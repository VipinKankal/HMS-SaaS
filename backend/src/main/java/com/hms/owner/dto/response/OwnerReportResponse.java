package com.hms.owner.dto.response;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Reports and analytics response for the Hospital Owner (FLOW-03 Page 08).
 * All data derived from persisted records; no hardcoded values.
 */
public record OwnerReportResponse(
        UUID organizationId,
        String periodStart,
        String periodEnd,
        long totalPatientVisits,
        long totalConsultations,
        long visitsConsumed,
        long visitsAllowed,
        BigDecimal totalRevenue,
        String currencyCode,
        double subscriptionUtilizationPercent,
        List<BranchReportRow> branchComparisons,
        List<TrendPoint> historicalTrends
) {
    public record BranchReportRow(
            UUID branchId,
            String branchName,
            long visits,
            long consultations,
            BigDecimal revenue,
            double utilizationPercent
    ) { }

    public record TrendPoint(
            String date,
            long visits,
            BigDecimal revenue
    ) { }
}
