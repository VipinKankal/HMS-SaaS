package com.hms.roles.hospitalowner.dashboard.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Alerts and notifications response for the Hospital Owner (FLOW-03 Page 09).
 */
public record OwnerAlertsResponse(
        List<AlertItem> alerts,
        long unreadCount
) {
    public record AlertItem(
            UUID id,
            String type,
            String severity,
            String title,
            String message,
            Integer thresholdPercent,
            Integer currentUsagePercent,
            String status,
            Instant readAt,
            Instant createdAt,
            UUID branchId
    ) { }
}
