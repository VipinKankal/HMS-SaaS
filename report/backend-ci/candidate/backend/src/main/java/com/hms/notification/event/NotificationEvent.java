package com.hms.modules.notification.event;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * A business event that may produce one or more notifications (spec 39). Published inside the
 * business transaction and only materialized after that transaction commits.
 */
public record NotificationEvent(
        UUID organizationId,
        UUID branchId,
        UUID userId,
        UUID patientId,
        String eventType,
        String channel,
        String recipient,
        String templateCode,
        Map<String, Object> templateParams,
        String title,
        String body,
        Instant scheduledAt
) { }
