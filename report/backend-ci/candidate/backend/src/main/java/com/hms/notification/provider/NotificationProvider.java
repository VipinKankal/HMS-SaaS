package com.hms.modules.notification.provider;

import com.hms.modules.notification.dto.request.NotificationPayload;
/**
 * Transport for a single notification channel (email, SMS, in-app, push). Implementations perform
 * the real provider call; the default development implementation only records the attempt.
 */
public interface NotificationProvider {

    String name();

    boolean supports(String channel);

    /**
     * Sends the payload and returns an opaque provider message id.
     */
    String send(String channel, String to, NotificationPayload payload) throws Exception;
}
