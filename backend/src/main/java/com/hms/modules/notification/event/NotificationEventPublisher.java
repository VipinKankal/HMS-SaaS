package com.hms.modules.notification.event;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

/**
 * Publishes a business notification event. Business services call this inside their transaction;
 * the event is materialized only after that transaction commits (spec 39, 53).
 */
@Component
public class NotificationEventPublisher {

    private final ApplicationEventPublisher events;

    public NotificationEventPublisher(ApplicationEventPublisher events) {
        this.events = events;
    }

    public void publish(NotificationEvent event) {
        events.publishEvent(event);
    }
}
