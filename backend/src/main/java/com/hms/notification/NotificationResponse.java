package com.hms.notification;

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
        Instant createdAt,
        Instant updatedAt
) { }
