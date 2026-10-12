package com.hms.notification;

import java.time.Instant;
import java.util.UUID;

public record NotificationLogResponse(
        UUID id,
        UUID notificationId,
        String providerName,
        String providerMessageId,
        Integer attemptNumber,
        String status,
        String responseCode,
        String responseMessage,
        Instant attemptedAt
) { }
