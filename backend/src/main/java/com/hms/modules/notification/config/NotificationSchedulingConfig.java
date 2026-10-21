package com.hms.modules.notification.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Enables the notification queue worker. The worker bean itself is conditional on
 * {@code hms.notification.worker.enabled}.
 */
@Configuration
@EnableScheduling
public class NotificationSchedulingConfig {
}
