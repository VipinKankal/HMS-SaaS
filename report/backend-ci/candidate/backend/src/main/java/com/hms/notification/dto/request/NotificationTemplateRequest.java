package com.hms.notification.dto.request;

import java.util.UUID;

public record NotificationTemplateRequest(
        UUID organizationId,
        String code,
        String channel,
        String subjectTemplate,
        String bodyTemplate,
        String languageCode,
        String status
) { }
