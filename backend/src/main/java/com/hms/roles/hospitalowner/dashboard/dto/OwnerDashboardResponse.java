package com.hms.roles.hospitalowner.dashboard.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Aggregated dashboard data for the Hospital Owner (FLOW-03 Page 01).
 * All values are scoped to the authenticated owner's organization.
 */
public record OwnerDashboardResponse(
        UUID organizationId,
        String organizationName,
        long totalBranches,
        long activeBranches,
        long activeSubscriptions,
        long pendingSubscriptions,
        long totalVisitsConsumed,
        long totalVisitsAllowance,
        long totalVisitsRemaining,
        BigDecimal totalRevenue,
        String currencyCode,
        long activeAdmins,
        List<BranchSummary> branchSummaries,
        List<UsageTrendPoint> usageTrends,
        List<AlertSummary> alerts
) {
    public record BranchSummary(
            UUID branchId,
            String branchName,
            String status,
            String planName,
            String subscriptionStatus,
            boolean adminLoggedIn,
            long visitsConsumed,
            long visitsAllowance,
            long visitsRemaining,
            long usagePercent,
            BigDecimal revenue,
            Instant subscriptionEndDate
    ) { }

    public record UsageTrendPoint(
            String period,
            long visitsConsumed
    ) { }

    public record AlertSummary(
            String type,
            String severity,
            String title,
            String message,
            Instant createdAt
    ) { }
}
