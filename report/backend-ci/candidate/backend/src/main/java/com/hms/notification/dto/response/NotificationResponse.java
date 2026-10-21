package com.hms.modules.notification.dto.response;

import java.time.Instant;
import java.util.UUID;

public record NotificationResponse(
        UUID id,
        UUID organizationId,
        UUID branchId,
        UUID userId,
        UUID patientId,
        String eventType,
        String channel,
        String recipient,
        String title,
        String body,
        String status,
        Integer attemptCount,
        Integer maxAttempts,
        Instant scheduledAt,
        Instant sentAt,
        Instant readAt,
        Instant createdAt,
        Instant updatedAt
) { }
