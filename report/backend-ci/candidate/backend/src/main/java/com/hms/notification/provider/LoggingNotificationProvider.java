package com.hms.modules.notification.provider;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import com.hms.modules.notification.dto.request.NotificationPayload;
/**
 * Default development provider. It performs no external call and must be replaced by a real
 * email/SMS provider adapter in a production deployment. It never logs payload bodies or
 * recipient secrets (spec 60).
 */
@Component
public class LoggingNotificationProvider implements NotificationProvider {

    private static final Logger log = LoggerFactory.getLogger(LoggingNotificationProvider.class);
    // IN_APP is delivered by durable persistence and the portal read API.
    // External channels must use a real adapter and fail closed when none is configured.
    private static final Set<String> CHANNELS = Set.of("IN_APP");

    @Override
    public String name() {
        return "in-app";
    }

    @Override
    public boolean supports(String channel) {
        return channel != null && CHANNELS.contains(channel.toUpperCase(Locale.ROOT));
    }

    @Override
    public String send(String channel, String to, NotificationPayload payload) {
        if (!supports(channel)) {
            throw new com.hms.common.exception.ExternalServiceException("NOTIFICATION_CHANNEL_UNSUPPORTED",
                    "External notification delivery requires a configured provider");
        }
        log.debug("Notification accepted by development provider for channel {}", channel);
        return "local-" + UUID.randomUUID();
    }
}
