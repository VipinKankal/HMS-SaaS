package com.hms.notification;

import java.util.Map;

public record NotificationPayload(
        String title,
        String body,
        Map<String, Object> data
) { }
