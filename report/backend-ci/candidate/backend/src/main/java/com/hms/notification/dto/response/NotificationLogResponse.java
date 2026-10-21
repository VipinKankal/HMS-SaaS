package com.hms.modules.notification.dto.response;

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
