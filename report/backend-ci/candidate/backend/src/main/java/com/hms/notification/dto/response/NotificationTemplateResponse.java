package com.hms.modules.notification.dto.response;

import java.time.Instant;
import java.util.UUID;

public record NotificationTemplateResponse(
        UUID id,
        UUID organizationId,
        String code,
        String channel,
        String subjectTemplate,
        String bodyTemplate,
        String languageCode,
        String status,
        Instant createdAt,
        Instant updatedAt
) { }
