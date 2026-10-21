package com.hms.modules.notification.dto.request;

import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Authorized, caller-initiated notification. Tenant scope is derived from the authenticated user,
 * never from the request body (spec 7, 9).
 */
public record NotificationRequest(
        UUID userId,
        UUID patientId,
        @Size(max = 100) String eventType,
        @Size(max = 30) String channel,
        @Size(max = 500) String title,
        @Size(max = 20000) String body,
        @Size(max = 100) String templateCode,
        Map<String, Object> templateParams,
        @Size(max = 255) String recipient,
        Instant scheduledAt
) { }
