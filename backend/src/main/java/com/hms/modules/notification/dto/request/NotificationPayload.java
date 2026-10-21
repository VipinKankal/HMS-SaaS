package com.hms.modules.notification.dto.request;

import java.util.Map;

public record NotificationPayload(
        String title,
        String body,
        Map<String, Object> data
) { }
